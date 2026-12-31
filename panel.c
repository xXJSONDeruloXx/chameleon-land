#define _GNU_SOURCE
#include <dlfcn.h>
#include <fcntl.h>
#include <stdint.h>
#include <stdbool.h>
#include <string.h>
#include <sys/mman.h>
#include <unistd.h>
#include <stdio.h>
#include <poll.h>
#include "audio.h"
int poll(struct pollfd *fds,nfds_t n,int timeout){
    int (*fn)(struct pollfd*,nfds_t,int)=dlsym(RTLD_NEXT,"poll");
    return fn(fds,n,timeout>12&&dlsym(RTLD_NEXT,"mux_input_wait")?12:timeout);
}

typedef struct {unsigned flags,format; int w,h,pitch; void *pixels;} Surface;
typedef struct {
    unsigned type,reserved;
    uint64_t time;
    unsigned window,which,scan,key;
    unsigned short mod,raw;
    bool down,repeat;
    char pad[128];
} Key;
static volatile unsigned *bus;
static unsigned held;
typedef struct {char key[64],name[128];int builtin,connected;} Source;
int mux_input_source_get(int index,Source *source){
    int (*next)(int,Source*)=dlsym(RTLD_NEXT,"mux_input_source_get");
    int ok=next(index,source);
    if(ok&&!index){
        strcpy(source->name,"Android controller");
        source->connected=1;
    }
    return ok;
}
uint64_t mux_input_source_pressed_mask(int index){
    uint64_t (*fn)(int)=dlsym(RTLD_NEXT,"mux_input_source_pressed_mask");
    uint64_t mask=fn?fn(index):0;
    if(!index&&bus){
        const unsigned ids[]={1,4,12,13,15,16,17,18,0,3,6,9,7,10,29,0};
        unsigned down=bus[4]&65535;
        while(down){mask|=1ULL<<ids[__builtin_ctz(down)];down&=down-1;}
    }
    return mask;
}
void *SDL_CreateWindow(const char *title,int w,int h,uint64_t flags,int h2,unsigned f2){
    void *(*create)(const char*,int,int,uint64_t,int,unsigned)=dlsym(RTLD_NEXT,"SDL_CreateWindow");
    if(!dlsym(RTLD_NEXT,"SDL_DestroySurface"))return create(title,w,h,flags,h2,f2);
    return create(title,w,h,flags&~1ULL,0,0);
}
static int init(void){
    if(bus)return 1;
    int fd=open("/run/panel",O_RDWR);
    if(fd<0)return 0;
    void *p=mmap(NULL,SHARED_SIZE,PROT_READ|PROT_WRITE,MAP_SHARED,fd,0);
    close(fd);
    if(p==MAP_FAILED)return 0;
    bus=p;
    return 1;
}
static void *device;
static int sample_rate;
void *SDL_OpenAudioDeviceStream(unsigned id,const int *spec,void *cb,void *ctx){
    void *(*open_stream)(unsigned,const int*,void*,void*)=dlsym(RTLD_NEXT,"SDL_OpenAudioDeviceStream");
    void *stream=open_stream(id,spec,cb,ctx);
    if(spec&&spec[0]==0x8010&&spec[1]==2){
        device=stream;sample_rate=spec[2];
    }
    return stream;
}
bool SDL_PutAudioStreamData(void *stream,const void *data,int len){
    bool (*put)(void*,const void*,int)=dlsym(RTLD_NEXT,"SDL_PutAudioStreamData");
    if(stream==device&&data)publish_audio(bus,sample_rate,data,len,0);
    return put(stream,data,len);
}
bool SDL_PollEvent(void *event){
    static bool (*poll)(void *);
    if(!poll)poll=dlsym(RTLD_NEXT,"SDL_PollEvent");
    if(!dlsym(RTLD_NEXT,"SDL_DestroySurface"))return poll(event);
    if(event&&init()){
        bus[12]++;
        unsigned mask=bus[4];
        unsigned edge=held^mask;
        if(edge){
            static const unsigned scan[16]={42,9,224,225,82,81,80,79,44,21,20,8,29,6,58,40};
            unsigned i=__builtin_ctz(edge);
            held^=1u<<i;
            if(i<16){
                Key k={.type=(mask>>i&1)?0x300:0x301,.scan=scan[i],.down=(mask>>i)&1};
                unsigned (*convert)(unsigned,unsigned short,bool)=dlsym(RTLD_NEXT,"SDL_GetKeyFromScancode");
                k.key=convert(k.scan,0,false);
                bus[10]++;
                bus[11]=k.scan;
                memcpy(event,&k,128);
                return true;
            }
        }
    }
    return poll(event);
}
bool SDL_RenderPresent(void *renderer){
    static bool (*present)(void *);
    static Surface *(*read_pixels)(void*,void*);
    static Surface *(*convert)(void*,unsigned);
    static void (*release)(void*);
    if(!present){
        present=dlsym(RTLD_NEXT,"SDL_RenderPresent");
        read_pixels=dlsym(RTLD_NEXT,"SDL_RenderReadPixels");
        convert=dlsym(RTLD_NEXT,"SDL_ConvertSurface");
        release=dlsym(RTLD_NEXT,"SDL_DestroySurface");
    }
    if(!release)return present(renderer);
    if(init()){
        Surface *raw=read_pixels(renderer,NULL);
        if(raw){
            Surface *s=raw->format==0x16762004?raw:convert(raw,0x16762004);
            if(s&&s->w>0&&s->h>0&&s->w*s->h<=1920*1080){
                __atomic_add_fetch(bus+9,1,__ATOMIC_SEQ_CST);
                for(int y=0;y<s->h;y++)memcpy((void*)(bus+1024+s->w*y),(char*)s->pixels+s->pitch*y,4*s->w);
                bus[5]=s->w;bus[6]=s->h;
                __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
                __atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
            }
            if(s&&s!=raw)release(s);
            release(raw);
        }
    }
    return present(renderer);
}
