// In Net 2900. GPL-3.0. Accept Android RGBA stripes, with one shared row of diffusion residuals.
#include <jni.h>
#include <android/bitmap.h>
#include <stdlib.h>
#include <math.h>
#include "hiscoa-compress.h"

JNIEXPORT jbyteArray JNICALL Java_vn_innet_usb_Sheet_encode(JNIEnv* e,jclass c,jobject bm,jint lines,jboolean last,jint mode,jint tone,jintArray carry) {
    AndroidBitmapInfo inf;
    if(AndroidBitmap_getInfo(e,bm,&inf)||inf.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||
       inf.width<3200||inf.width>5120||inf.width%8!=0||lines<1||lines>64||inf.height<(unsigned)lines||(*e)->GetArrayLength(e,carry)<(jint)inf.width+2) return NULL;
    uint8_t* rgba=0;
    if(AndroidBitmap_lockPixels(e,bm,(void**)&rgba)) return NULL;
    int *err=(*e)->GetIntArrayElements(e,carry,NULL);
    const int width=inf.width,stride=width/8;
    uint8_t mono[640*64]={0};
    if(!err){ AndroidBitmap_unlockPixels(e,bm); return NULL; }
    int lut[256];
    for(int i=0;i<256;i++) lut[i]=(int)round(255*pow(i/255.,pow(1.17,tone)));
    for(int y=0;y<lines;y++){
        uint8_t *p=rgba+y*inf.stride;
        int next=0,forward=0;
        for(int x=0;x<width;x++,p+=4){
            int l=lut[(54*p[0]+183*p[1]+19*p[2]+128)>>8];
            // Strengthen thin strokes too, even when their centre is already pure black.
            if(tone>0){
                int left=x>0?p[-4]:255,right=x+1<width?p[4]:255;
                int edge=left<right?left:right;
                int thick=255-((255-edge)*tone+2)/4;
                if(l>thick)l=thick;
            } else if(tone<0 && l<128){
                if(mode)l+=(-tone)*16;
                else if((x*3+y*5)%16 < -tone)l=255;
            }
            int v=l;
            if(mode){
                v+=(err[x+1]+forward)/16;
                if(v<0)v=0;
                if(v>255)v=255;
                int d=v-(v<128?0:255);
                err[x]+=3*d;
                err[x+1]=next+5*d;
                next=d;
                forward=7*d;
            }
            if(v<(mode?128:159)) mono[y*stride+(x>>3)]|=128>>(x&7);
        }
        err[0]=0;
    }
    (*e)->ReleaseIntArrayElements(e,carry,err,0);
    AndroidBitmap_unlockPixels(e,bm);
    size_t cap=stride*lines*2+64;
    uint8_t *out=calloc(1,cap);
    if(!out) return NULL;
    size_t size=hiscoa_compress_band(out,cap,mono,stride,lines,last?HISCOA_EOB_LAST:HISCOA_EOB_NORMAL,&hiscoa_default_params);
    jbyteArray result=NULL;
    if(size>0 && size<cap){
        result=(*e)->NewByteArray(e,size);
        if(result)(*e)->SetByteArrayRegion(e,result,0,size,(jbyte*)out);
    }
    free(out);
    return result;
}
