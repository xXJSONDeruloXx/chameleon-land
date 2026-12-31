#include <stdio.h>
#include <stdint.h>
#include <string.h>

extern void *eglGetDisplay(void *);
extern int eglInitialize(void *,int *,int *);
extern int eglChooseConfig(void *,const int *,void **,int,int *);
extern void *eglCreatePbufferSurface(void *,void *,const int *);
extern void *eglCreateContext(void *,void *,void *,const int *);
extern int eglMakeCurrent(void *,void *,void *,void *);
extern const char *glGetString(unsigned);
extern void glClearColor(float,float,float,float);
extern void glClear(unsigned);
extern void glReadPixels(int,int,int,int,unsigned,unsigned,void *);

int main(void){
    void *d=eglGetDisplay(NULL),*cfg;
    int count=0;
    const int config[]={0x3033,1,0x3040,4,0x3024,8,0x3023,8,0x3022,8,0x3038};
    const int surface[]={0x3057,32,0x3056,32,0x3038};
    const int context[]={0x3098,2,0x3038};
    if(!d||!eglInitialize(d,NULL,NULL))return 1;
    if(!eglChooseConfig(d,config,&cfg,1,&count)||count!=1)return 2;
    void *s=eglCreatePbufferSurface(d,cfg,surface);
    void *c=eglCreateContext(d,cfg,NULL,context);
    if(!s||!c||!eglMakeCurrent(d,s,s,c))return 3;
    const char *gpu=glGetString(0x1f01);
    if(!gpu)return 4;
    printf("%s\n",gpu);
    uint8_t pixel[4]={0};
    glClearColor(1,0,1,1);
    glClear(0x4000);
    glReadPixels(16,16,1,1,0x1908,0x1401,pixel);
    return !(pixel[0]==255&&pixel[1]==0&&pixel[2]==255&&strstr(gpu,"zink")&&(strstr(gpu,"Adreno")||strstr(gpu,"Turnip")||strstr(gpu,"FD")));
}
