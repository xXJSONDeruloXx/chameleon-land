#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

ssize_t readlink(const char *path,char *buffer,size_t size){
    // ArkOS EmulationStation needs its argv[0] fallback for PRoot's virtual exe link.
    if(!strcmp(program_invocation_short_name,"emulationstation")&&!strcmp(path,"/proc/self/exe")){
        errno=ENOENT;
        return -1;
    }
    return readlinkat(AT_FDCWD,path,buffer,size);
}
