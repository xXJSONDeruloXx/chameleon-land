#include <sys/mman.h>
#include <sys/wait.h>
#include <sys/prctl.h>
#include <fcntl.h>
#include <signal.h>
#include <unistd.h>
#include <stdlib.h>
#include <linux/input.h>
#include <sys/time.h>
#include <string.h>
#include "audio.h"
static void miyoo_input(unsigned mask,int mini){
    static int fd=-1;
    static unsigned held;
    static const unsigned codes[]={29,56,97,28,103,108,105,106,57,42,18,20,15,14,1};
    if(fd<0)fd=open(mini?"root/dev/input/event0":"root/dev/input/event3",O_RDWR|O_NONBLOCK|O_CLOEXEC);
    if(fd<0)return;
    unsigned edges=(mask^held)&32767;
    while(edges){
        int i=__builtin_ctz(edges);edges&=edges-1;
        struct timeval tv;
        gettimeofday(&tv,NULL);
        // MinUI for A30 reads the 32-bit Linux input_event ABI.
        struct {int sec,usec;unsigned short type,code;int value;} event={tv.tv_sec,tv.tv_usec,EV_KEY,codes[i],(mask>>i)&1};
        if(write(fd,&event,sizeof(event))==sizeof(event)){
            held^=1<<i;
            if(mini){event.type=EV_SYN;event.code=SYN_REPORT;event.value=0;write(fd,&event,sizeof(event));}
        }
        else{close(fd);fd=-1;held=0;break;}
    }
}
static void flip_input(unsigned mask){
    static int fd=-1;
    static unsigned held;
    static const unsigned codes[]={304,307,314,315,17,17,16,16,305,308,310,311,2,5,316};
    if(fd<0)fd=open("root/dev/input/event5",O_RDWR|O_NONBLOCK|O_CLOEXEC);
    if(fd<0)return;
    unsigned edges=(mask^held)&32767;
    while(edges){
        int i=__builtin_ctz(edges);edges&=edges-1;
        int axis=(i>=4&&i<=7),trigger=(i==12||i==13);
        struct input_event event={.type=axis||trigger?EV_ABS:EV_KEY,.code=codes[i]};
        event.value=mask&(1<<i)?(trigger?255:axis&&!(i&1)?-1:1):0;
        gettimeofday(&event.time,NULL);
        if(write(fd,&event,sizeof(event))==sizeof(event))held^=1<<i;
        else{close(fd);fd=-1;held=0;break;}
    }
}
static volatile sig_atomic_t leaving;
static void finish(int sig){leaving=1;}
int main(int argc,char **argv){
    signal(SIGTERM,finish);
    prctl(PR_SET_PDEATHSIG,SIGTERM);
    if(argc<3||getppid()==1)return 1;
    int fd=open("root/run/panel",O_RDWR);
    if(fd<0)return 2;
    volatile unsigned *bus=mmap(NULL,SHARED_SIZE,PROT_READ|PROT_WRITE,MAP_SHARED,fd,0);
    close(fd);
    if(bus==MAP_FAILED)return 3;
    pid_t child=fork();
    if(child<0)return 4;
    if(child==0){
        setsid();
        execv(argv[1],argv+1);
        _exit(127);
    }
    int paused=0,status=0;
    int flip=getenv("SPRUCE_INPUT")!=NULL;
    int a30=getenv("A30_INPUT")!=NULL;
    int mini=getenv("MINI_INPUT")!=NULL;
    unsigned *fb=MAP_FAILED;
    if(mini){
        int display=open("root/dev/fb0",O_RDONLY|O_CLOEXEC);
        if(display>=0){
            fb=mmap(NULL,640*480*4*3,PROT_READ,MAP_SHARED,display,0);
            close(display);
        }
    }
    if(flip||a30||mini)signal(SIGPIPE,SIG_IGN);
    while(!leaving&&!bus[3]){
        if(waitpid(child,&status,WNOHANG)==child)break;
        if(paused!=bus[2]){
            paused=bus[2];
            kill(-child,paused?SIGSTOP:SIGCONT);
        }
        if(flip)flip_input(bus[20]?0:bus[4]);
        if(a30||mini)miyoo_input(mini&&bus[23]?0:bus[4],mini);
        if(!paused&&fb!=MAP_FAILED){
            // The Mini panel is mounted upside down.
            static unsigned previous[640*480];
            unsigned offset=bus[22];
            unsigned *page=fb+(offset<=960?offset*640:0);
            if(memcmp(previous,page,sizeof(previous))){
                memcpy(previous,page,sizeof(previous));
                __atomic_add_fetch(bus+9,1,__ATOMIC_SEQ_CST);
                for(int i=0;i<640*480;i++){
                    unsigned bgra=previous[640*480-1-i];
                    bus[1024+i]=0xff000000|(bgra&0xff00)|((bgra&255)<<16)|((bgra>>16)&255);
                }
                bus[5]=640;bus[6]=480;
                __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
                __atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
            }
        }
        usleep(flip||a30?8000:mini&&!paused?16000:25000);
    }
    kill(-child,SIGKILL);
    waitpid(child,NULL,0);
    return WIFEXITED(status)?WEXITSTATUS(status):128;
}
