#include <stdint.h>
#define CHANNEL_OFFSET (1024+1920*1080)
#define SHARED_SIZE ((CHANNEL_OFFSET+16384)*4)
static void publish_audio(volatile unsigned *panel,int rate,const void *samples,int bytes,int floating){
    if(!panel||rate<8000||rate>192000||bytes<4)return;
    unsigned cursor=panel[8];
    int frames=bytes/(floating?8:4);
    volatile unsigned *ring=panel+CHANNEL_OFFSET;
    if(floating){
        const float *src=samples;
        for(int i=0;i<frames;i++){
            int l=(int)(src[2*i]*32767),r=(int)(src[2*i+1]*32767);
            l=l>32767?32767:l< -32768?-32768:l;
            r=r>32767?32767:r< -32768?-32768:r;
            ring[(cursor+i)&16383]=(uint16_t)l|((uint32_t)(uint16_t)r<<16);
        }
    }else{
        const uint32_t *src=samples;
        for(int i=0;i<frames;i++)ring[(cursor+i)&16383]=src[i];
    }
    panel[7]=rate;
    __atomic_store_n(panel+8,cursor+frames,__ATOMIC_RELEASE);
}
