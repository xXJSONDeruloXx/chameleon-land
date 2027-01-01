#include "../miyoo.c"
#include <assert.h>
#include <stdio.h>

int main(void){
    unsetenv("CHAM_GL");
    Surface src={0,6,7,5,16},dst={0,11,13,9,56};
    assert(!MI_SYS_MMA_Alloc(NULL,src.pitch*src.h,&src.base));
    assert(!MI_SYS_MMA_Alloc(NULL,dst.pitch*dst.h,&dst.base));
    uint16_t *input=resolve(src.base,80);
    for(int i=0;i<40;i++)input[i]=(uint16_t[]){0xf800,0x7e0,0x1f,0xffff,0}[i%5];
    char *expected=resolve(dst.base,504),actual[504];
    Rect s={1,1,5,3},d={2,1,10,7};
    for(int format=11;format<=14;format+=3){
        dst.fmt=format;
        for(int rotation=0;rotation<4;rotation++)for(int mirror=0;mirror<4;mirror++){
            int opts[18]={[16]=mirror,[17]=rotation};
            memset(expected,0x77,sizeof(actual));
            memset(actual,0x77,sizeof(actual));
            assert(!MI_GFX_BitBlit(&src,&s,&dst,&d,opts,NULL));
            assert(mini_blit((char*)input,&src,s,actual,&dst,d,mirror,rotation));
            assert(!memcmp(actual,expected,sizeof(actual)));
        }
    }
    puts("Mini GLES rotation, mirror, crop, scaling, pitch and channel tests passed");
}
