package io.github.nuanki.memepulse;
import java.util.*;
/** Byte budget estimation and deterministic, stratified sampling. No Android dependencies. */
final class StudioSizeMath {
    static final class Band {
        final long bytes,low,high;final boolean exact;
        Band(long n,long l,long h,boolean e){bytes=n;low=l;high=h;exact=e;}
        boolean fits(){return bytes<=StudioEncodingPlan.LIMIT;}
        boolean safe(){return high<=StudioEncodingPlan.LIMIT;}
    }
    // Each pair: the transition index (1 = second frame) and how many transitions it represents.
    static List<int[]> samples(int frames,int maximum){
        int n=Math.max(0,frames-1),count=Math.min(n,maximum);List<int[]> out=new ArrayList<>();
        for(int i=0;i<count;i++){
            int a=1+i*n/count,b=1+(i+1)*n/count;
            int width=b-a;int jitter=width<=1?0:(int)((i*137L+width/2+1)%width);
            out.add(new int[]{a+jitter,width});
        }return out;
    }
    static Band band(long first,int[] sizes,int[] weights){
        if(sizes.length!=weights.length)throw new IllegalArgumentException();
        long sum=0,transitions=0;double squares=0;boolean exact=true;
        for(int i=0;i<sizes.length;i++){if(sizes[i]<0||weights[i]<1)throw new IllegalArgumentException();sum+=(long)sizes[i]*weights[i];transitions+=weights[i];squares+=(double)sizes[i]*sizes[i]*weights[i];exact&=weights[i]==1;}
        long base=StudioEncodingPlan.HEADER+first;
        // A completely static animation still requires two frames.
        long estimate=base+(sum==0?first:sum);
        if(exact)return new Band(estimate,estimate,estimate,true);
        double mean=sum/(double)Math.max(1,transitions);
        double variance=Math.max(0,squares/Math.max(1,transitions)-mean*mean);
        double spread=Math.max(.12,Math.min(.55,Math.sqrt(variance)/Math.max(1,mean)*1.5/Math.sqrt(Math.max(1,sizes.length))));
        long low=Math.max(base,Math.round(base+sum*(1-spread)));
        long high=Math.max(estimate,Math.round(base+sum*(1+spread)));
        if(sum==0){low=estimate;high=estimate+first*Math.max(1,Math.round(transitions*.15));}
        return new Band(estimate,Math.min(low,estimate),high,false);
    }
    /** Approximate scaling to a different number of transitions, only for selecting a sampling rate. */
    static long scaled(Band band,long first,int oldFrames,int newFrames){
        double ratio=Math.max(0,newFrames-1)/(double)Math.max(1,oldFrames-1);
        return Math.max(StudioEncodingPlan.HEADER+first*2,StudioEncodingPlan.HEADER+first+Math.round(Math.max(0,band.bytes-StudioEncodingPlan.HEADER-first)*ratio));
    }
    static String kb(long bytes){return String.format(Locale.US,"%.0f KB",bytes/1000d);}
}
