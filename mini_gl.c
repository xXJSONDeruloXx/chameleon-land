#define _GNU_SOURCE
#define WL_EGL_PLATFORM
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <fcntl.h>
#include <unistd.h>
#include <stdio.h>
#include <errno.h>
#include "mini_gl.h"

static GLuint program,texture;
static EGLContext context;
static int setup(void){
    EGLDisplay display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
    EGLConfig config;
    EGLint count;
    const EGLint attrs[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT,
        EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE};
    const EGLint size[]={EGL_WIDTH,640,EGL_HEIGHT,480,EGL_NONE};
    const EGLint version[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
    if(!eglInitialize(display,NULL,NULL)||!eglChooseConfig(display,attrs,&config,1,&count)||count!=1)return 0;
    EGLSurface surface=eglCreatePbufferSurface(display,config,size);
    context=eglCreateContext(display,config,EGL_NO_CONTEXT,version);
    if(!surface||!context||!eglMakeCurrent(display,surface,surface,context))return 0;
    const char *vertex="#version 300 es\n"
        "void main(){gl_Position=vec4(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.,0.,1.);}";
    const char *fragment="#version 300 es\n"
        "precision highp float; precision highp int;"
        "uniform sampler2D image; uniform ivec4 src,op; out vec4 pixel;"
        "void main(){ivec2 p=ivec2(gl_FragCoord.xy);"
        "ivec2 uv=(op.z&1)!=0?p.yx*src.zw/op.yx:p*src.zw/op.xy;"
        "if((op.w&1)!=0)uv.x=src.z-1-uv.x;"
        "if((op.w&2)!=0)uv.y=src.w-1-uv.y;"
        "vec4 c=texelFetch(image,src.xy+uv,0);pixel=(op.w&4)!=0?c.bgra:c;}";
    GLuint v=glCreateShader(GL_VERTEX_SHADER),f=glCreateShader(GL_FRAGMENT_SHADER);
    glShaderSource(v,1,&vertex,NULL);glCompileShader(v);
    glShaderSource(f,1,&fragment,NULL);glCompileShader(f);
    program=glCreateProgram();
    glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program);
    GLint linked=0;
    glGetProgramiv(program,GL_LINK_STATUS,&linked);
    if(!linked)return 0;
    glUseProgram(program);
    glGenTextures(1,&texture);glBindTexture(GL_TEXTURE_2D,texture);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
    glDisable(GL_DITHER);
    glPixelStorei(GL_UNPACK_ALIGNMENT,1);
    return glGetError()==GL_NO_ERROR;
}

int mini_blit(char *from,Surface *a,Rect s,char *to,Surface *b,Rect d,int mirror,int rotation){
    static int ready,reported;
    if(b->fmt==6||d.w>640||d.h>480||b->pitch%4||a->pitch%(a->fmt==6?2:4))return 0;
    if(!ready)ready=setup()?1:-1;
    if(ready<0||eglGetCurrentContext()!=context)return 0;
    int rgb=a->fmt==6;
    glPixelStorei(GL_UNPACK_ROW_LENGTH,a->pitch/(rgb?2:4));
    glTexImage2D(GL_TEXTURE_2D,0,rgb?GL_RGB:GL_RGBA,a->w,a->h,0,rgb?GL_RGB:GL_RGBA,
        rgb?GL_UNSIGNED_SHORT_5_6_5:GL_UNSIGNED_BYTE,from);
    glViewport(0,0,d.w,d.h);
    int flags=(mirror&3)^(rotation>=2?1:0)^((rotation==1||rotation==2)?2:0)^(((rgb||a->fmt==14)!=(b->fmt==14))?4:0);
    glUniform4i(glGetUniformLocation(program,"src"),s.x,s.y,s.w,s.h);
    glUniform4i(glGetUniformLocation(program,"op"),d.w,d.h,rotation,flags);
    glDrawArrays(GL_TRIANGLES,0,3);
    glPixelStorei(GL_PACK_ROW_LENGTH,b->pitch/4);
    glReadPixels(0,0,d.w,d.h,GL_RGBA,GL_UNSIGNED_BYTE,to+d.y*b->pitch+d.x*4);
    if(glGetError()!=GL_NO_ERROR)return 0;
    if(!reported){
        int fd=open("/tmp/gpu.active",O_CREAT|O_TRUNC|O_WRONLY|O_NOFOLLOW,0600);
        if(fd>=0){
            dprintf(fd,"GL renderer %s %s\n",program_invocation_short_name,glGetString(GL_RENDERER));
            close(fd);
        }
        reported=1;
    }
    return 1;
}
