#define _GNU_SOURCE
#include <dlfcn.h>
#include <stdint.h>
#include <sys/mman.h>
#include <fcntl.h>
#include <unistd.h>
#include <string.h>
#include <time.h>
#include "audio.h"
typedef struct {
    int freq;uint16_t format;uint8_t channels,silent;uint16_t samples,padding;unsigned size;
    void (*callback)(void*,uint8_t*,int);
    void *userdata;
} Spec;
static Spec audio;
static unsigned (*open_device)(const char*,int,const Spec*,Spec*,int);
static volatile uint32_t *bus;
static int (*output)(void*,int*,int*);
static int (*readback)(void*,void*,unsigned,void*,int);
static void (*present)(void*);
static void *(*renderer)(void*,int,unsigned);
static void *(*window)(const char*,int,int,int,int,unsigned);
static int (*mode)(int,int*);
static void (*pump)(void);
static int (*push)(void*);
static int (*peep)(void*,int,int,unsigned,unsigned);
static int (*poll_event)(void*);
static unsigned held;
static void fill_audio(void *arg,uint8_t *data,int len){
    audio.callback(audio.userdata,data,len);
    publish_audio(bus,audio.freq,data,len,audio.format==0x8120);
}
static unsigned playback(const char *name,int capture,const Spec *want,Spec *got,int flags){
    if(!capture&&want&&want->callback&&want->channels==2&&(want->format==0x8010||want->format==0x8120)){
        audio=*want;
        Spec adjusted=*want;
        adjusted.callback=fill_audio;
        return open_device(name,capture,&adjusted,got,0);
    }
    return open_device(name,capture,want,got,flags);
}
static unsigned char keys[512];
static const unsigned scans[]={27,22,41,40,82,81,80,79,29,4,20,8,6,25,58,42};
static const unsigned codes[]={120,115,27,13,0x40000052,0x40000051,0x40000050,0x4000004f,122,97,113,101,99,118,0x4000003a,8};
static void inject(void){
    if(!bus)return;
    unsigned mask=bus[4]&65535,edges=mask^held;
    held=mask;
    while(edges){
        int i=__builtin_ctz(edges);edges&=edges-1;
        unsigned down=(mask>>i)&1;
        unsigned event[16]={down?0x300:0x301,0,1,down,scans[i],codes[i]};
        keys[scans[i]]=down;
        push(event);
    }
}
static void pump_keys(void){pump();inject();}
static int events(void *ev,int n,int a,unsigned min,unsigned max){if(a!=0)inject();return peep(ev,n,a,min,max);}
static int next_key(void *ev){inject();return poll_event(ev);}
static const unsigned char *keyboard(int *n){inject();if(n)*n=512;return keys;}
static int display(int id,int *m){int rc=mode(id,m);if(!rc){m[1]=640;m[2]=480;}return rc;}
static void *create_window(const char *name,int x,int y,int w,int h,unsigned flags){
    return window(name,x,y,w>0?w:640,h>0?h:480,flags&~0x1003U);
}
static void *create_renderer(void *win,int index,unsigned flags){return renderer(win,-1,1|(flags&8));}
static void frame(void *r){
    static int64_t next;
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC,&ts);
    int64_t now=ts.tv_sec*1000000000LL+ts.tv_nsec;
    if(next>now)usleep((next-now)/1000);
    if(now-next>50000000)next=now;
    next+=16666667;
    int w,h;
    if(bus&&!output(r,&w,&h)&&w>0&&h>0&&w<=1920&&h<=1080){
        __atomic_add_fetch(bus+9,1,__ATOMIC_SEQ_CST);
        int ok=readback(r,NULL,0x16762004,(void*)(bus+1024),4*w);
        bus[5]=w;bus[6]=h;
        __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
        if(!ok)__atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
    }
    present(r);
}
int SDL_DYNAPI_entry(unsigned version,void **table,unsigned size){
    void *sdl=dlopen("libSDL2-2.0.so.0",RTLD_NOW|RTLD_LOCAL);
    int (*fill)(unsigned,void**,unsigned)=sdl?dlsym(sdl,"SDL_DYNAPI_entry"):NULL;
    if(!fill||size<471*sizeof(void*)||fill(version,table,size))return -1;
    int fd=open("/run/panel",O_RDWR);
    if(fd>=0){
        void *map=mmap(NULL,SHARED_SIZE,PROT_READ|PROT_WRITE,MAP_SHARED,fd,0);
        if(map!=MAP_FAILED)bus=map;
        close(fd);
    }
    // Linux SDL 2.32.10 jump table slots from SDL_dynapi_procs.h.
    open_device=table[40];table[40]=playback;
    pump=table[75];peep=table[76];poll_event=table[81];push=table[84];
    renderer=table[260];output=table[264];readback=table[304];present=table[305];
    mode=table[464];window=table[470];
    table[75]=pump_keys;table[76]=events;table[81]=next_key;table[176]=keyboard;
    table[260]=create_renderer;table[305]=frame;table[464]=display;table[470]=create_window;
    return 0;
}
