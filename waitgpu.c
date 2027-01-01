#include <fcntl.h>
#include <unistd.h>
#include <errno.h>

int main(int argc,char **argv){
    for(int i=1;i<argc;i++){
        int ready=0;
        for(int n=0;n<200;n++){
            int fd=open(argv[i],O_RDONLY);
            if(fd<0){
                if(errno!=ENOENT)return 1;
                ready=1;
                break;
            }
            char state=0;
            ssize_t bytes=read(fd,&state,1);
            close(fd);
            if(bytes<0||state=='F')return 1;
            if(state=='S'){ready=1;break;}
            usleep(25000);
        }
        if(!ready)return 1;
    }
    return 0;
}
