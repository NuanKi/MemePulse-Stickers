package io.github.nuanki.memepulse;

import java.util.ArrayList;
import java.util.List;

/** Pixel-independent crop and timing math; shared by preview and export. */
final class StudioMath {
    static final int CANVAS=512, MAX_MS=10000;
    static float[] fit(float w,float h,boolean fill,float anchorX,float anchorY){
        if(w<=0||h<=0)throw new IllegalArgumentException("Invalid source");
        float s=fill?Math.max(512f/w,512f/h):Math.min(512f/w,512f/h);
        float dw=w*s,dh=h*s;
        float x=(512-dw)*(fill?anchorX:.5f),y=(512-dh)*(fill?anchorY:.5f);
        return new float[]{x,y,x+dw,y+dh};
    }
    static int duration(long start,long end,float speed){return (int)Math.round((end-start)/(double)speed);}
    static List<Long> times(long start,long end,int fps,float speed){
        int n=Math.max(2,(int)Math.ceil(duration(start,end,speed)*fps/1000d));
        List<Long> result=new ArrayList<>();
        for(int i=0;i<n;i++)result.add(Math.min(end-1,start+Math.round(i*(end-start)/(double)n)));
        return result;
    }
    static int frameDuration(int duration,int index,int count){return Math.round((index+1)*duration/(float)count)-Math.round(index*duration/(float)count);}
}
