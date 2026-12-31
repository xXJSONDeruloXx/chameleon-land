#define _GNU_SOURCE
#include <dlfcn.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <stdarg.h>
#include <stdint.h>
#include <string.h>
#include <sys/mman.h>
#include <unistd.h>
#include "audio.h"

static int pad=-1;
static volatile unsigned *keys;
static unsigned held;

int open(const char *path,int flags,...){
    int (*next)(const char*,int,...)=dlsym(RTLD_NEXT,"open");
    if(!strcmp(path,"/dev/input/event0")){
        int fd=next("/run/panel",O_RDONLY|O_CLOEXEC);
        if(fd<0)return fd;
        if(!keys){
            void *map=mmap(NULL,4096,PROT_READ,MAP_SHARED,fd,0);
            if(map==MAP_FAILED){close(fd);return -1;}
            keys=map;
        }
        pad=fd;held=0;return fd;
    }
    if((flags&O_CREAT)||(flags&O_TMPFILE)==O_TMPFILE){
        va_list ap;va_start(ap,flags);mode_t mode=va_arg(ap,mode_t);va_end(ap);
        return next(path,flags,mode);
    }
    return next(path,flags);
}
ssize_t read(int fd,void *dst,size_t size){
    if(fd>=0&&fd==pad&&size==sizeof(struct input_event)){
        static const unsigned short codes[]={304,308,314,315,544,545,546,547,305,307,310,311,312,313,139,318};
        unsigned mask=keys[4]&65535,edges=mask^held;
        if(!edges){errno=EAGAIN;return -1;}
        int i=__builtin_ctz(edges);
        held^=1U<<i;
        struct input_event event={.type=EV_KEY,.code=codes[i],.value=(held>>i)&1};
        gettimeofday(&event.time,NULL);
        memcpy(dst,&event,sizeof(event));return sizeof(event);
    }
    ssize_t (*next)(int,void*,size_t)=dlsym(RTLD_NEXT,"read");
    return next(fd,dst,size);
}
int close(int fd){
    if(fd==pad)pad=-1;
    int (*next)(int)=dlsym(RTLD_NEXT,"close");
    return next(fd);
}
