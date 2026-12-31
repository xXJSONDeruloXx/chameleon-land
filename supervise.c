#include <sys/mman.h>
#include <sys/wait.h>
#include <sys/prctl.h>
#include <fcntl.h>
#include <signal.h>
#include <unistd.h>
#include <stdlib.h>
#include <linux/input.h>
#include <sys/time.h>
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
    volatile unsigned *bus=mmap(NULL,4096,PROT_READ|PROT_WRITE,MAP_SHARED,fd,0);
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
    if(flip)signal(SIGPIPE,SIG_IGN);
    while(!leaving&&!bus[3]){
        if(waitpid(child,&status,WNOHANG)==child)break;
        if(paused!=bus[2]){
            paused=bus[2];
            kill(-child,paused?SIGSTOP:SIGCONT);
        }
        if(flip)flip_input(bus[20]?0:bus[4]);
        usleep(flip?8000:25000);
    }
    kill(-child,SIGKILL);
    waitpid(child,NULL,0);
    return WIFEXITED(status)?WEXITSTATUS(status):128;
}
