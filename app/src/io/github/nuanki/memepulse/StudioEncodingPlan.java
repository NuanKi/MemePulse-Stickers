package io.github.nuanki.memepulse;

import java.util.*;
/** Pure rate/size policy; the canvas resolution is never reduced to satisfy a byte budget. */
final class StudioEncodingPlan {
    static final int LIMIT=500000, HEADER=44, AUTO_MIN_QUALITY=20;
    static final int MAX_UPWARD_TRIALS=3;
    static final int[] USER_RATES={0,8,12,15,20,24,25,30,48,50,60};
    static int nativeTarget(int source,float speed){return Math.max(3,Math.min(60,Math.round(source*speed)));}
    static List<Integer> rates(int requested,int source,float speed){
        if(requested>0)return Collections.singletonList(Math.min(60,requested));
        int max=nativeTarget(source,speed);
        TreeSet<Integer> r=new TreeSet<>(Comparator.reverseOrder());r.add(max);
        for(int n:new int[]{60,50,48,40,36,30,28,25,24,22,20,18,16,15,14,12,10,8,6,5,4,3})if(n<=max)r.add(n);
        return new ArrayList<>(r);
    }
    static int startIndex(List<Integer> rates,int duration,double bytesPerFrame){
        if(rates.size()==1||bytesPerFrame<=0)return 0;
        // Sampled transitions are approximate. A little headroom tests a faster candidate first.
        double estimated=(LIMIT-HEADER)*1000d/(Math.max(100,duration)*Math.max(24,bytesPerFrame))*1.2;
        for(int i=0;i<rates.size();i++)if(rates.get(i)<=estimated)return Math.max(0,i-1);
        return Math.max(0,rates.size()-2);
    }
    static int[] qualities(int requested,int fps){
        if(requested>=0)return new int[]{Math.max(1,Math.min(100,requested))};
        // Automatic quality trades compression for motion, never a smaller canvas.
        // At each candidate rate, the encoder picks the highest quality that fits.
        return new int[]{AUTO_MIN_QUALITY,30,40,55,70,85,95,100};
    }
    static boolean prefer(int candidateRate,int candidateQuality,int currentRate,int currentQuality){
        return candidateRate>currentRate||(candidateRate==currentRate&&candidateQuality>currentQuality);
    }
    // A successful candidate at the quality floor guides how much faster to test.
    // Permit modest measurement uncertainty and avoid unbounded repeated encoding.
    static boolean tryFaster(int lowBytes,int rate,int faster){
        if(rate<=0||faster<=rate)return false;
        double projected=HEADER+(Math.max(0,lowBytes-HEADER)*(double)faster/rate);
        return projected<=LIMIT*1.20;
    }
    static int[] changed(int[] prev,int[] next,int width,int height){
        if(prev==null)return new int[]{0,0,width,height};
        int left=width,top=height,right=-1,bottom=-1;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){int i=y*width+x;if(prev[i]!=next[i]){if(x<left)left=x;if(x>right)right=x;if(y<top)top=y;bottom=y;}}
        if(right<0)return null;
        // WebP ANMF offsets are expressed in two-pixel units.
        left&=~1;top&=~1;
        return new int[]{left,top,right+1-left,bottom+1-top};
    }
    static int nextIndex(List<Integer> rates,int index){return Math.min(rates.size(),index+1);}
}
