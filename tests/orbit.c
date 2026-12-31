/* Original GBA homebrew. Reach the gold squares with the D-pad. */
#define REG(n) (*(volatile unsigned short *)(0x04000000+(n)))
static volatile unsigned short *const vram=(void *)0x06000000;
static void rect(int x,int y,int w,int h,unsigned short color){
    for(int j=y;j<y+h;j++)for(int i=x;i<x+w;i++)vram[240*j+i]=color;
}
__asm__(".section .start,\"ax\"\n b game\n.org 160\n.ascii \"ORBIT       CLQA01\"\n.byte 0x96\n.org 192\n.text");
void game(void){
    int x=24,y=72,tx=80,ty=72,hits=0;
    REG(0)=0x403;
    rect(0,0,240,160,0x28a2);
    for(int i=0;i<240;i+=16)for(int j=0;j<160;j+=16)rect(i,j,1,1,0x5146);
    for(;;){
        while(REG(6)>=160){}
        while(REG(6)<160){}
        int key=~REG(0x130);
        rect(x,y,10,10,0x28a2);
        if((key&16)&&x<228)x+=2;
        if((key&32)&&x>1)x-=2;
        if((key&64)&&y>11)y-=2;
        if((key&128)&&y<148)y+=2;
        if(x+9>=tx&&x<=tx+7&&y+9>=ty&&y<=ty+7){
            rect(tx,ty,8,8,0x28a2);
            hits=(hits+1)&15;
            tx=20+((hits*89)&191);ty=16+((hits*43)&127);
            rect(0,0,240,6,0x28a2);rect(0,0,hits*15,6,0x177f);
        }
        rect(tx,ty,8,8,0x177f);
        rect(x,y,10,10,key&1?0x001f:0x7fe4);
        rect(x+6,y+2,2,2,0);
    }
}
