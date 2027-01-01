#include <stdint.h>
typedef struct {uint64_t base;unsigned fmt,w,h,pitch;} Surface;
typedef struct {int x,y,w,h;} Rect;
int mini_blit(char *,Surface *,Rect,char *,Surface *,Rect,int,int);
