#define _GNU_SOURCE
#include <dlfcn.h>
#include <stdio.h>
#include <stdint.h>
#include <sys/mman.h>
#include <fcntl.h>
#include <unistd.h>
#include <string.h>
#include <time.h>
#include <stdlib.h>
#include <pthread.h>
#include <errno.h>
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
static int frontend;
static int spruce,rock_es,rock_game;
static int (*initialize_subsystem)(unsigned);
static int accelerated;
static int flip_init(unsigned flags){
    setenv("SDL_VIDEODRIVER",accelerated?"offscreen":"dummy",1);
    setenv("SDL_RENDER_DRIVER",accelerated?"opengles2":"software",1);
    setenv("SDL_AUDIODRIVER","dummy",1);
    return initialize_subsystem(flags);
}
// NextUI's H700 code needs a context for viewport and sync. SDL does the drawing.
static void *software_context(void *window){return window;}
static int select_context(void *window,void *context){return 0;}
static void close_context(void *context){}
static int (*blend)(void*,int);
static int compatible_blend(void *texture,int mode){
    return blend(texture,mode>8?1:mode);
}
static void pace(void);
static void swap_window(void *window){
    pace();
    static void (*swap)(volatile uint32_t*);
    if(!swap)swap=dlsym(RTLD_DEFAULT,"swap_core");
    if(swap)swap(bus);
}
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
static pthread_mutex_t mutex=PTHREAD_MUTEX_INITIALIZER;
static pthread_t thread;
static int opened,paused;
static void lock_audio(void){pthread_mutex_lock(&mutex);}
static void unlock_audio(void){pthread_mutex_unlock(&mutex);}
static void pause_audio(int value){lock_audio();paused=value;unlock_audio();}
static void *stream_audio(void *arg){
    uint8_t samples[32768];
    struct timespec deadline;
    clock_gettime(CLOCK_MONOTONIC,&deadline);
    for(;;){
        lock_audio();
        if(!opened){unlock_audio();break;}
        if(!paused){
            memset(samples,0,audio.size);
            fill_audio(NULL,samples,audio.size);
        }
        unlock_audio();
        struct timespec now;
        clock_gettime(CLOCK_MONOTONIC,&now);
        int64_t late=((int64_t)now.tv_sec-deadline.tv_sec)*1000000000LL+now.tv_nsec-deadline.tv_nsec;
        if(late>50000000||late<0)deadline=now;
        deadline.tv_nsec+=audio.samples*1000000000LL/audio.freq;
        deadline.tv_sec+=deadline.tv_nsec/1000000000;
        deadline.tv_nsec%=1000000000;
        clock_nanosleep(CLOCK_MONOTONIC,TIMER_ABSTIME,&deadline,NULL);
    }
    return NULL;
}
static void close_audio(void){
    lock_audio();int join=opened;opened=0;unlock_audio();
    if(join)pthread_join(thread,NULL);
}
static int open_legacy(Spec *want,Spec *got){
    if(opened||!want||!want->callback||want->channels!=2||want->format!=0x8010||
       want->freq<8000||want->freq>192000||!want->samples||want->samples>8192)return -1;
    audio=*want;audio.size=audio.samples*4;audio.silent=0;
    if(got)*got=audio;
    opened=paused=1;
    if(pthread_create(&thread,NULL,stream_audio,NULL)){opened=0;return -1;}
    return 0;
}
static const unsigned scans[]={27,22,41,40,82,81,80,79,29,4,20,8,6,25,58,42};
static const unsigned codes[]={120,115,27,13,0x40000052,0x40000051,0x40000050,0x4000004f,122,97,113,101,99,118,0x4000003a,8};
static void inject(void){
    if(!bus||frontend==4)return;
    unsigned mask=bus[4]&65535,edges=mask^held;
    held=mask;
    while(edges){
        int i=__builtin_ctz(edges);edges&=edges-1;
        unsigned down=(mask>>i)&1;
        unsigned event[16]={down?0x300:0x301,0,1,down,scans[i],codes[i]};
        if(rock_es>=2){
            static const unsigned map[]={40,46,42,44,82,81,80,79,41,45,20,26,6,25,44,42};
            static const unsigned sym[]={13,61,8,32,0x40000052,0x40000051,0x40000050,0x4000004f,27,45,113,119,99,118,32,8};
            event[4]=map[i];event[5]=sym[i];
        }else if(rock_es){
            static const unsigned map[]={29,4,229,40,82,81,80,79,27,22,20,26,6,25,58,42};
            event[4]=map[i];
            event[5]=i==2?0x400000e5:i==11?119:codes[i==0?8:i==8?0:i==1?9:i==9?1:i];
        }else if(frontend==3){
            static const unsigned flip[]={224,226,228,40,82,81,80,79,44,225,43,42,75,78,41,230};
            event[4]=flip[i];event[5]=flip[i]==44?32:flip[i]==40?13:flip[i]==41?27:0x40000000|flip[i];
        }else if(frontend){
            static const unsigned joy[]={0,2,6,7,0,0,0,0,1,3,4,5,10,11,8,9};
            event[2]=0;
            if(i>=4&&i<=7){
                event[0]=0x602;
                event[3]=((mask&16?1:0)|(mask&32?4:0)|(mask&64?8:0)|(mask&128?2:0))<<8;
            }else{
                event[0]=down?0x603:0x604;
                event[3]=(frontend==2&&(i==0||i==8)?1-joy[i]:joy[i])|(down<<8);
            }
        }
        keys[frontend==3||rock_es?event[4]:scans[i]]=down;
        push(event);
    }
}
static void pump_keys(void){pump();inject();}
static int events(void *ev,int n,int a,unsigned min,unsigned max){if(a!=0)inject();return peep(ev,n,a,min,max);}
static int next_key(void *ev){inject();return poll_event(ev);}
static int (*timed_event)(void *,int);
static int next_timed(void *ev,int timeout){
    inject();
    return timed_event(ev,timeout<0||timeout>16?16:timeout);
}
static const unsigned char *keyboard(int *n){inject();if(n)*n=512;return keys;}
static int display(int id,int *m){int rc=mode(id,m);if(!rc){m[1]=640;m[2]=480;}return rc;}
static void *create_window(const char *name,int x,int y,int w,int h,unsigned flags){
    return window(name,x,y,w>0?w:640,h>0?h:480,flags&~(accelerated?0x1001U:0x1003U));
}
static void report_gpu(void){
    const char *(*get)(unsigned)=dlsym(RTLD_DEFAULT,"glGetString");
    if(!get){
        void *gles=dlopen("libGLESv2.so.2",RTLD_LAZY);
        if(gles)get=dlsym(gles,"glGetString");
    }
    const char *name=get?get(0x1f01):NULL;
    if(name){
        int fd=open("/tmp/gpu.active",O_CREAT|O_TRUNC|O_WRONLY|O_NOFOLLOW,0600);
        if(fd>=0){
            dprintf(fd,"GL renderer %s %s\n",program_invocation_short_name,name);
            close(fd);
        }
    }
}
static void *create_renderer(void *win,int index,unsigned flags){
    if(accelerated){
        void *r=renderer(win,-1,2|(flags&8));
        if(r){report_gpu();return r;}
        setenv("SDL_RENDER_DRIVER","software",1);
    }
    return renderer(win,-1,1|(flags&8));
}
static void pace(void){
    static int64_t next;
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC,&ts);
    int64_t now=ts.tv_sec*1000000000LL+ts.tv_nsec;
    if(next>now&&next-now<50000000)usleep((next-now)/1000);
    if(now-next>50000000)next=now;
    next+=16666667;
}
static void frame(void *r){
    pace();
    int w,h;
    if(bus&&!output(r,&w,&h)&&w>0&&h>0&&w<=1920&&h<=1080){
        static uint32_t staging[1920*1080];
        int full[4]={0,0,w,h};
        if((spruce&&bus[20])||rock_game)memset(staging,0,w*h*4);
        int ok=readback(r,spruce||rock_game?full:NULL,0x16762004,staging,4*w);
        if(ok){present(r);return;}
        __atomic_fetch_or(bus+9,1,__ATOMIC_SEQ_CST);
        memcpy((void*)(bus+1024),staging,w*h*4);
        bus[5]=w;bus[6]=h;
        __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
        __atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
    }
    present(r);
}
static void (*rock_swap)(void*);
static void (*pixels)(int,int,int,int,unsigned,unsigned,void*);
static void rock_frame(void *window){
    static uint32_t rgba[480][640];
    static int reported;
    if(!reported){report_gpu();reported=1;}
    if(bus&&pixels){
        pace();
        pixels(0,0,640,480,0x1908,0x1401,rgba);
        __atomic_add_fetch(bus+9,1,__ATOMIC_SEQ_CST);
        for(int y=0;y<480;y++)for(int x=0;x<640;x++){
            uint32_t p=rgba[479-y][x];
            bus[1024+y*640+x]=0xff000000|p;
        }
        bus[5]=640;bus[6]=480;
        __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
        __atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
    }
    rock_swap(window);
}
int SDL_DYNAPI_entry(unsigned version,void **table,unsigned size){
    const char *platform=getenv("CHAMELEON");
    if(platform)frontend=!strcmp(platform,"h700")?2:!strcmp(platform,"my355")?3:(!strcmp(platform,"rgb30")||!strcmp(platform,"my282"))?4:1;
    if(frontend){setenv("SDL_VIDEODRIVER","dummy",1);setenv("SDL_AUDIODRIVER","dummy",1);}
    if(getenv("CHAM_GL")&&(!strcmp(program_invocation_short_name,"minui.elf")||!strcmp(program_invocation_short_name,"nextui.elf")||!strcmp(program_invocation_short_name,"minarch.elf")||!strcmp(program_invocation_short_name,"retroarch")||!strcmp(program_invocation_short_name,"ra64.universal")||
        (getenv("SPRUCE_INPUT")&&(!strcmp(program_invocation_short_name,"MainUI")||!strcmp(program_invocation_short_name,"python3.10"))))){
        accelerated=1;
        unsetenv("SDL_VIDEO_EGL_DRIVER");
        unsetenv("SDL_VIDEO_GL_DRIVER");
        setenv("SDL_VIDEODRIVER","offscreen",1);
        setenv("SDL_RENDER_DRIVER","opengles2",1);
    }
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
    if(getenv("SPRUCE_INPUT")){
        spruce=1;
        if(bus)bus[20]=!strcmp(program_invocation_short_name,"ra64.universal");
        initialize_subsystem=table[14];table[14]=flip_init;
    }
    if(frontend>=3||(platform&&!strcmp(platform,"tg5040"))){
        table[37]=open_legacy;table[43]=pause_audio;table[51]=lock_audio;
        table[53]=unlock_audio;table[55]=close_audio;
    }
    pump=table[75];peep=table[76];poll_event=table[81];push=table[84];
    renderer=table[260];output=table[264];readback=table[304];present=table[305];
    mode=table[464];window=table[470];
    table[75]=pump_keys;table[76]=events;table[81]=next_key;table[176]=keyboard;
    rock_game=getenv("ROCK_GAME")!=NULL;
    if(!strcmp(program_invocation_short_name,"emulationstation")&&size>=524*sizeof(void*)){
        rock_es=(getenv("ARK_INPUT")||getenv("KNULLI_INPUT"))?2:1;
        if(rock_es>=2){timed_event=table[83];table[83]=next_timed;}
        pixels=dlsym(RTLD_DEFAULT,"glReadPixels");
        rock_swap=table[522];table[522]=rock_frame;
        return 0;
    }
    table[260]=create_renderer;table[305]=frame;table[464]=display;table[470]=create_window;
    if(frontend==2&&size>=524*sizeof(void*)){
        if(accelerated){
            pixels=dlsym(RTLD_DEFAULT,"glReadPixels");
            rock_swap=table[522];table[522]=rock_frame;
            return 0;
        }
        table[515]=software_context;table[516]=select_context;table[523]=close_context;
        blend=table[272];table[272]=compatible_blend;table[522]=swap_window;
    }
    return 0;
}
