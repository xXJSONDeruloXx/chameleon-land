#include <sys/mman.h>
#include <sys/wait.h>
#include <sys/prctl.h>
#include <fcntl.h>
#include <signal.h>
#include <unistd.h>
#include <stdlib.h>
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
    while(!leaving&&!bus[3]){
        if(waitpid(child,&status,WNOHANG)==child)break;
        if(paused!=bus[2]){
            paused=bus[2];
            kill(-child,paused?SIGSTOP:SIGCONT);
        }
        usleep(25000);
    }
    kill(-child,SIGKILL);
    waitpid(child,NULL,0);
    return WIFEXITED(status)?WEXITSTATUS(status):128;
}
