#include "../miyoo.c"
#include <assert.h>
#include <stdio.h>

int main(void){
    Surface src={0,6,2,2,4},dst={0,11,4,4,16};
    assert(!MI_SYS_MMA_Alloc(NULL,8,&src.base));
    assert(!MI_SYS_MMA_Alloc(NULL,64,&dst.base));
    void *p=NULL,*q=NULL;
    assert(!MI_SYS_Mmap(src.base,8,&p,1));
    assert(!MI_SYS_Mmap(dst.base,64,&q,1));
    uint16_t colors[]={0xf800,0x07e0,0x001f,0xffff};
    memcpy(p,colors,8);
    unsigned *out=q;
    int opts[18]={0};
    opts[17]=2;
    assert(!MI_GFX_BitBlit(&src,NULL,&dst,NULL,opts,NULL));
    assert(out[0]==0xffffffff&&out[5]==out[0]);
    assert(out[3]==0xff0000ff&&out[12]==0xff00ff00&&out[15]==0xffff0000);
    Rect crop={1,0,1,1};
    assert(!MI_GFX_BitBlit(&src,&crop,&dst,NULL,NULL,NULL));
    for(int i=0;i<16;i++)assert(out[i]==0xff00ff00);
    crop.x=-1;
    assert(MI_GFX_BitBlit(&src,&crop,&dst,NULL,NULL,NULL)<0);
    assert(MI_SYS_MemcpyPa(dst.base+57,src.base,8)<0);
    assert(!MI_SYS_MemcpyPa(dst.base+56,src.base,8));
    assert(!memcmp(out+14,colors,8));
    assert(!MI_SYS_MMA_Free(src.base));
    assert(!MI_SYS_MMA_Free(dst.base));
    assert(!resolve(src.base,1));

    static unsigned bus[SHARED_SIZE/4];
    panel=bus;
    unsigned char event[24];
    bus[4]=1<<14;
    assert(SDL_PollEvent(event)&&event[0]==2&&event[8]==(305&255));
    assert(SDL_PollEvent(event)&&event[0]==2&&event[8]==13);
    assert(!SDL_PollEvent(event));
    bus[4]=0;
    assert(SDL_PollEvent(event)&&event[0]==3);
    assert(SDL_PollEvent(event)&&event[0]==3);
    assert(!SDL_PollEvent(event));
    uint16_t mono[]={1234,0x8000};
    Audio frame={.buffer={mono},.len=sizeof(mono)};
    assert(!MI_AO_SendFrame(0,0,&frame,0));
    assert(bus[7]==48000&&bus[8]==2);
    assert(bus[CHANNEL_OFFSET]==1234*65537u&&bus[CHANNEL_OFFSET+1]==0x80008000);
    puts("Mini display, memory, input and audio tests passed");
}
