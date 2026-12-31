#include <stddef.h>
// Android controls the hardware mixer. Advertise a card with no adjustable channels.
static int android_mixer;
void *mixer_open(unsigned card){return card?NULL:&android_mixer;}
unsigned mixer_get_num_ctls(void *m){return 0;}
void *mixer_get_ctl_by_name(void *m,const char *name){return NULL;}
void mixer_close(void *m){}
void glFinish(void){}
void glViewport(int x,int y,int w,int h){}

#include <stdint.h>
#include <string.h>
static uint32_t pixels[1920*1080];
static int width,height;
static void upload(int w,int h,unsigned format,unsigned type,const uint32_t *src){
    if(!src||format!=0x1908||type!=0x1401||w<1||h<1||w>1920||h>1080||w*h<width*height)return;
    width=w;height=h;
    memcpy(pixels,src,w*h*4);
}
void glTexImage2D(unsigned t,int l,int i,int w,int h,int b,unsigned f,unsigned type,const void *src){
    if(!l)upload(w,h,f,type,src);
}
void glTexSubImage2D(unsigned t,int l,int x,int y,int w,int h,unsigned f,unsigned type,const void *src){
    if(!l&&!x&&!y)upload(w,h,f,type,src);
}
// Minarch uploads the converted core frame as RGBA before shader passes.
void swap_core(volatile uint32_t *bus){
    if(!bus||!width)return;
    __atomic_add_fetch(bus+9,1,__ATOMIC_SEQ_CST);
    for(int i=0;i<width*height;i++){
        uint32_t c=pixels[i];
        bus[1024+i]=0xff000000|(c&0xff00)|((c&255)<<16)|((c>>16)&255);
    }
    bus[5]=width;bus[6]=height;
    __atomic_add_fetch(bus+9,1,__ATOMIC_RELEASE);
    __atomic_add_fetch(bus,1,__ATOMIC_RELEASE);
    width=height=0;
}
