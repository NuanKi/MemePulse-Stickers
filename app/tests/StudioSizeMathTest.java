package io.github.nuanki.memepulse;
import java.util.*;
public final class StudioSizeMathTest {
    static int count;
    static void check(boolean b){count++;if(!b)throw new AssertionError("Size estimate "+count);}
    public static void main(String[] args){
        for(int frames=2;frames<=600;frames++){
            List<int[]> p=StudioSizeMath.samples(frames,12);int total=0,prev=0;
            check(p.size()==Math.min(12,frames-1));
            for(int[] x:p){check(x[0]>prev&&x[0]<frames&&x[1]>0);prev=x[0];total+=x[1];}
            check(total==frames-1);
        }
        StudioSizeMath.Band exact=StudioSizeMath.band(1000,new int[]{100,200,300},new int[]{1,1,1});
        check(exact.exact&&exact.bytes==1644&&exact.low==1644&&exact.high==1644);
        StudioSizeMath.Band staticExact=StudioSizeMath.band(500,new int[]{0,0},new int[]{1,1});
        check(staticExact.exact&&staticExact.bytes==1044);
        StudioSizeMath.Band weighted=StudioSizeMath.band(1000,new int[]{2000,4000,3000},new int[]{20,20,20});
        check(!weighted.exact&&weighted.bytes==181044&&weighted.low<=weighted.bytes&&weighted.high>=weighted.bytes);
        check(weighted.fits()&&weighted.safe());
        StudioSizeMath.Band over=StudioSizeMath.band(1000,new int[]{8000,10000},new int[]{40,40});
        check(over.bytes>500000&&!over.fits()&&!over.safe());
        StudioSizeMath.Band staticEstimate=StudioSizeMath.band(500,new int[]{0,0},new int[]{30,30});
        check(!staticEstimate.exact&&staticEstimate.bytes==1044&&staticEstimate.high>staticEstimate.bytes);
        StudioSizeMath.Band near=StudioSizeMath.band(1000,new int[]{8000,8000},new int[]{30,30});
        check(near.fits()&&!near.safe());
        check(StudioSizeMath.scaled(over,1000,81,40)<over.bytes);
        check(StudioSizeMath.scaled(staticEstimate,500,61,31)>=1044);
        System.out.println("StudioSizeMath: "+count+" assertions passed");
    }
}
