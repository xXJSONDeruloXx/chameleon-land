#define _GNU_SOURCE
#include <stdarg.h>
#include <string.h>
#include <unistd.h>
#include <errno.h>
#include <sys/ioctl.h>
#include <sys/syscall.h>
#include <linux/fb.h>
#include <linux/input.h>
#include <fcntl.h>
#include <stdlib.h>
#include <time.h>
#include <sys/mman.h>
#include "audio.h"

#define DISPLAY 0x6000000
#define FRAME (640*480*4*3)
static volatile unsigned *panel;
static void *shared(const char *path,size_t bytes){
    int fd=open(path,O_RDWR|O_CLOEXEC);
    if(fd<0)return NULL;
    void *p=mmap(NULL,bytes,PROT_READ|PROT_WRITE,MAP_SHARED,fd,0);
    close(fd);
    return p==MAP_FAILED?NULL:p;
}

static void bit(void *bytes,unsigned len,unsigned index){
    if(index/8<len)((unsigned char*)bytes)[index/8]|=1u<<(index%8);
}

int ioctl(int fd,unsigned long cmd,...){
    va_list args;
    va_start(args,cmd);
    void *data=va_arg(args,void*);
    va_end(args);
    if(cmd==_IO('a',0))return 0;
    if(cmd==_IO('a',1)){
        int power=open("/sys/class/power_supply/battery/capacity",O_RDONLY);
        if(power<0)return -1;
        char text[8]={0};
        int n=read(power,text,sizeof(text)-1);
        close(power);
        if(n<=0)return -1;
        int level=atoi(text);
        ((int*)data)[1]=level>=50?478+level:level>=20?((level+1068)*8+16)/17:(level+244)*31/16;
        return 0;
    }
    if(cmd==FBIOGET_VSCREENINFO){
        struct fb_var_screeninfo *v=data;
        *v=(struct fb_var_screeninfo){
            .xres=640,.yres=480,.xres_virtual=640,.yres_virtual=480,
            .bits_per_pixel=32,.red={16,8,0},.green={8,8,0},.blue={0,8,0},.transp={24,8,0}
        };
        return 0;
    }
    if(cmd==FBIOGET_FSCREENINFO){
        struct fb_fix_screeninfo *f=data;
        *f=(struct fb_fix_screeninfo){.id="chameleon",.smem_start=DISPLAY,.smem_len=FRAME,.line_length=640*4,.visual=FB_VISUAL_TRUECOLOR};
        return 0;
    }
    if(cmd==FBIOPAN_DISPLAY||cmd==FBIOPUT_VSCREENINFO){
        if(!panel)panel=shared("/run/panel",SHARED_SIZE);
        if(panel)panel[22]=((struct fb_var_screeninfo*)data)->yoffset;
        return 0;
    }
    if(cmd==FBIOBLANK)return 0;
    if(cmd==EVIOCGVERSION){*(int*)data=EV_VERSION;return 0;}
    if(cmd==EVIOCGID){*(struct input_id*)data=(struct input_id){.bustype=BUS_VIRTUAL};return 0;}
    if(_IOC_TYPE(cmd)=='E'&&_IOC_DIR(cmd)==_IOC_READ){
        unsigned len=_IOC_SIZE(cmd),n=_IOC_NR(cmd);
        memset(data,0,len);
        if(n==6){
            unsigned count=len<sizeof("Chameleon")?len:sizeof("Chameleon");
            memcpy(data,"Chameleon",count);
            return count;
        }
        if(n==0x20){bit(data,len,EV_SYN);bit(data,len,EV_KEY);}
        if(n==0x20+EV_KEY){
            unsigned codes[]={29,56,97,28,103,108,105,106,57,42,18,20,15,14,1};
            for(unsigned i=0;i<sizeof(codes)/sizeof(*codes);i++)bit(data,len,codes[i]);
        }
        return len;
    }
    return syscall(SYS_ioctl,fd,cmd,data);
}

// Physical addresses are offsets within guest allocations or the Mini display.
static struct {void *base;unsigned len;} blocks[64];
static void *resolve(uint64_t token,unsigned len){
    if(token>=DISPLAY&&token<DISPLAY+FRAME&&len<=DISPLAY+FRAME-token){
        static char *fb;
        if(!fb)fb=shared("/dev/fb0",FRAME);
        return fb?fb+(token-DISPLAY):NULL;
    }
    for(int i=0;i<64;i++){
        uint64_t delta=token-(uintptr_t)blocks[i].base;
        if(delta<blocks[i].len&&len<=blocks[i].len-delta)return (void*)(uintptr_t)token;
    }
    return NULL;
}
int MI_SYS_MMA_Alloc(const char *heap,unsigned len,uint64_t *token){
    if(!len||len>128*1024*1024)return -1;
    for(int i=0;i<64;i++)if(!blocks[i].base){
        void *p=mmap(NULL,len,PROT_READ|PROT_WRITE,MAP_PRIVATE|MAP_ANONYMOUS,-1,0);
        if(p==MAP_FAILED)return -1;
        blocks[i].base=p;blocks[i].len=len;
        *token=(uintptr_t)p;
        return 0;
    }
    return -1;
}
int MI_SYS_MMA_Free(uint64_t token){
    for(int i=0;i<64;i++)if(token&&token==(uintptr_t)blocks[i].base){
        munmap(blocks[i].base,blocks[i].len);
        blocks[i].base=NULL;blocks[i].len=0;
        return 0;
    }
    return -1;
}
int MI_SYS_Mmap(uint64_t token,unsigned len,void **ptr,int cached){
    *ptr=resolve(token,len);
    return *ptr?0:-1;
}
int MI_SYS_MemsetPa(uint64_t to,unsigned value,unsigned len){
    void *p=resolve(to,len);
    if(!p)return -1;
    memset(p,value,len);
    return 0;
}
int MI_SYS_MemcpyPa(uint64_t to,uint64_t from,unsigned len){
    void *p=resolve(to,len),*q=resolve(from,len);
    if(!p||!q)return -1;
    memmove(p,q,len);
    return 0;
}
int MI_SYS_Init(void){return 0;}
int MI_SYS_Exit(void){return 0;}
int MI_SYS_Munmap(void *ptr,unsigned len){return 0;}
int MI_SYS_FlushInvCache(void *ptr,unsigned len){return 0;}
int MI_GFX_Open(void){return 0;}
int MI_GFX_Close(void){return 0;}
int MI_GFX_WaitAllDone(int all,uint16_t fence){return 0;}
#include "mini_gl.h"
#include <dlfcn.h>
static int accelerated(char *from,Surface *a,Rect s,char *to,Surface *b,Rect d,int mirror,int rotation){
    static int tried;
    static typeof(mini_blit) *blit;
    if(!tried){
        tried=1;
        if(getenv("CHAM_GL")){
            void *gl=dlopen("/gpu/mini_gl.so",RTLD_NOW);
            if(gl)blit=dlsym(gl,"mini_blit");
        }
    }
    return blit&&blit(from,a,s,to,b,d,mirror,rotation);
}
static char *pixels(Surface *s,Rect r){
    if(!s->w||s->w>4096||!s->h||s->h>4096||s->pitch>32768||
       r.x<0||r.y<0||r.w<=0||r.h<=0||r.w>s->w||r.h>s->h||r.x>s->w-r.w||r.y>s->h-r.h)return NULL;
    if(s->pitch<s->w*(s->fmt==6?2:4))return NULL;
    return resolve(s->base,s->h*s->pitch);
}
int MI_GFX_BitBlit(Surface *a,Rect *src,Surface *b,Rect *dst,int *opts,uint16_t *fence){
    Rect s=src?*src:(Rect){0,0,a->w,a->h},d=dst?*dst:(Rect){0,0,b->w,b->h};
    char *from=pixels(a,s),*to=pixels(b,d);
    if(!from||!to)return -1;
    int mirror=opts?opts[16]:0,rotation=opts?opts[17]:0;
    if(accelerated(from,a,s,to,b,d,mirror,rotation)){
        if(fence)*fence=0;
        return 0;
    }
    int map[4096];
    for(int x=0;x<d.w;x++)map[x]=x*((rotation&1)?s.h:s.w)/d.w;
    for(int y=0;y<d.h;y++){
        int row=y*((rotation&1)?s.w:s.h)/d.h;
        char *target=to+(y+d.y)*b->pitch;
        for(int x=0;x<d.w;x++){
            int u=(rotation&1)?row:map[x],v=(rotation&1)?map[x]:row;
            if((rotation>=2)^!!(mirror&1))u=s.w-u-1;
            if((rotation==1||rotation==2)^!!(mirror&2))v=s.h-v-1;
            char *line=from+(v+s.y)*a->pitch;
            unsigned c;
            if(a->fmt==6){
                unsigned p=((uint16_t*)line)[u+s.x];
                c=((p&0xf800)<<8)|((p&0x7e0)<<5)|((p&31)<<3);
                c|=0xff000000|((c>>5)&0x70007)|((c>>6)&0x300);
            }else c=((unsigned*)line)[u+s.x];
            if((a->fmt==14)!=(b->fmt==14))c=(c&0xff00ff00)|((c&255)<<16)|((c>>16)&255);
            if(b->fmt==6)((uint16_t*)target)[x+d.x]=((c>>8)&0xf800)|((c>>5)&0x7e0)|((c>>3)&31);
            else ((unsigned*)target)[x+d.x]=c;
        }
    }
    if(fence)*fence=0;
    return 0;
}

static int rate=48000,muted;
static uint64_t deadline;
static uint64_t now_ns(void){
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC,&t);
    return t.tv_sec*1000000000ull+t.tv_nsec;
}
typedef struct {int bits,mode;void *buffer[16];uint64_t timestamp;unsigned seq,len;} Audio;
int MI_AO_SetPubAttr(int dev,int *attr){
    if(attr[0]<8000||attr[0]>192000)return -1;
    rate=attr[0];
    return 0;
}
int MI_AO_Enable(int dev){
    if(!panel)panel=shared("/run/panel",SHARED_SIZE);
    return panel?0:-1;
}
int MI_AO_Disable(int dev){return 0;}
int MI_AO_EnableChn(int dev,int ch){return MI_AO_Enable(dev);}
int MI_AO_DisableChn(int dev,int ch){return 0;}
int MI_AO_SetMute(int dev,int mute){muted=mute;return 0;}
int MI_AO_ClearChnBuf(int dev,int ch){deadline=0;return 0;}
int MI_AO_QueryChnStat(int dev,int ch,unsigned *stat){
    uint64_t now=now_ns();
    if(deadline>now+1000000000ull)deadline=now;
    uint64_t queued=deadline>now?(deadline-now)*rate/1000000000ull:0;
    stat[0]=65536;
    stat[2]=queued>16384?65536:queued*4;
    stat[1]=stat[0]-stat[2];
    return 0;
}
int MI_AO_SendFrame(int dev,int ch,Audio *frame,int timeout){
    if(!panel||!frame->buffer[0]||frame->len>65536)return -1;
    unsigned frames=frame->len/(frame->mode?4:2);
    if(!muted){
        if(frame->mode)publish_audio(panel,rate,frame->buffer[0],frame->len,0);
        else for(unsigned start=0;start<frames;start+=512){
            unsigned stereo[512],n=frames-start>512?512:frames-start;
            for(unsigned i=0;i<n;i++)stereo[i]=((uint16_t*)frame->buffer[0])[start+i]*65537u;
            publish_audio(panel,rate,stereo,n*4,0);
        }
    }
    uint64_t now=now_ns();
    if(deadline<now||deadline>now+1000000000ull)deadline=now;
    deadline+=frames*1000000000ull/rate;
    uint64_t limit=now+16384ull*1000000000/rate;
    if(deadline>limit)usleep((deadline-limit)/1000);
    return 0;
}

#include <dlfcn.h>
// The bundled SDL 1.2 fbcon backend needs a VT. Keep its software
// surfaces and timers, routing the video device and keyboard here.
static unsigned video;
__attribute__((destructor)) static void reset_display(void){
    if(panel&&video){panel[22]=0;panel[23]=0;}
}
int SDL_InitSubSystem(unsigned flags){
    int (*init)(unsigned)=dlsym(RTLD_NEXT,"SDL_InitSubSystem");
    video|=flags&32;
    return init(flags&~32u);
}
int SDL_Init(unsigned flags){
    int (*init)(unsigned)=dlsym(RTLD_NEXT,"SDL_Init");
    video|=flags&32;
    return init(flags&~32u);
}
unsigned SDL_WasInit(unsigned flags){
    unsigned (*was)(unsigned)=dlsym(RTLD_NEXT,"SDL_WasInit");
    return was(flags)|(flags?flags&video:video);
}
void *SDL_SetVideoMode(int w,int h,int bits,unsigned flags){
    if(!panel)panel=shared("/run/panel",SHARED_SIZE);
    if(panel)panel[23]=1;
    void *(*create)(unsigned,int,int,int,unsigned,unsigned,unsigned,unsigned)=dlsym(RTLD_NEXT,"SDL_CreateRGBSurface");
    return create(0,w,h,bits,0,0,0,0);
}
typedef struct {
    unsigned flags;
    void *format;
    int width,height;
    uint16_t pitch;
    void *pixels;
} SdlFrame;
int SDL_Flip(SdlFrame *surface){
    if(!getenv("ONION_SWITCH")){
        int (*flip)(SdlFrame*)=dlsym(RTLD_NEXT,"SDL_Flip");
        return flip(surface);
    }
    if(!surface||!panel||!surface->pixels||surface->pitch!=2560||surface->width!=640||surface->height!=480)return -1;
    unsigned *target=resolve(DISPLAY,640*480*4);
    if(!target)return -1;
    Surface screen={0,0,640,480,2560};
    Rect full={0,0,640,480};
    if(accelerated(surface->pixels,&screen,full,(char*)target,&screen,full,0,2))return 0;
    for(unsigned i=0;i<640*480;i++)target[640*480-1-i]=((unsigned*)surface->pixels)[i];
    return 0;
}
static unsigned codes[]={306,308,305,13,273,274,276,275,32,304,101,116,9,8};
static unsigned buttons(void){
    if(!panel)panel=shared("/run/panel",SHARED_SIZE);
    unsigned mask=panel?panel[4]:0;
    return (mask&16384)?12:mask&16383;
}
unsigned char *SDL_GetKeyState(int *n){
    static unsigned char keys[323];
    unsigned mask=buttons();
    for(int i=0;i<14;i++)keys[codes[i]]=(mask>>i)&1;
    if(n)*n=323;
    return keys;
}
int SDL_PollEvent(unsigned char *event){
    static unsigned held;
    unsigned edges=buttons()^held;
    if(!edges)return 0;
    unsigned i=__builtin_ctz(edges);
    held^=1u<<i;
    if(event){
        memset(event,0,20);
        event[2]=(held>>i)&1;
        event[0]=event[2]?2:3;
        memcpy(event+8,codes+i,4);
    }
    return 1;
}
int SDL_PeepEvents(void *events,int count,int action,unsigned mask){return 0;}
