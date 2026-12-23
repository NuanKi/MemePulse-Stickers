package io.github.nuanki.memepulse;
import java.nio.file.*;
import java.util.*;
public final class StudioEncodingPlanTest {
    static int count;
    static void check(boolean x){count++;if(!x)throw new AssertionError("Encoding check "+count);}
    public static void main(String[] args)throws Exception{
        check(StudioEncodingPlan.rates(0,30,1).get(0)==30);
        check(StudioEncodingPlan.rates(0,120,1).get(0)==60);
        check(StudioEncodingPlan.rates(0,24,.5f).get(0)==12);
        check(StudioEncodingPlan.rates(0,30,2).get(0)==60);
        check(StudioEncodingPlan.rates(30,24,1).equals(Collections.singletonList(30)));
        check(StudioEncodingPlan.qualities(83,0)[0]==83);check(StudioEncodingPlan.qualities(83,0).length==1);
        check(StudioEncodingPlan.qualities(-1,0)[0]==20);check(StudioEncodingPlan.qualities(-1,24)[0]==20);
        check(StudioEncodingPlan.prefer(30,20,24,85));check(!StudioEncodingPlan.prefer(24,100,30,20));
        check(StudioEncodingPlan.prefer(30,40,30,20));check(!StudioEncodingPlan.prefer(30,20,30,40));
        check(StudioEncodingPlan.tryFaster(400000,24,30));check(!StudioEncodingPlan.tryFaster(490000,12,30));check(!StudioEncodingPlan.tryFaster(100000,30,24));
        int[] ladder=StudioEncodingPlan.qualities(-1,0);for(int i=1;i<ladder.length;i++)check(ladder[i]>ladder[i-1]);
        check(ladder[ladder.length-1]==100);
        List<Integer> r=StudioEncodingPlan.rates(0,60,1);check(StudioEncodingPlan.startIndex(r,10000,15000)>0);check(StudioEncodingPlan.startIndex(r,1000,100)==0);
        int[] a=new int[64],b=new int[64];check(StudioEncodingPlan.changed(a,b,8,8)==null);check(Arrays.equals(StudioEncodingPlan.changed(null,b,8,8),new int[]{0,0,8,8}));
        b[3+3*8]=0xff123456;check(Arrays.equals(StudioEncodingPlan.changed(a,b,8,8),new int[]{2,2,2,2}));
        b[7+7*8]=0xff000000;check(Arrays.equals(StudioEncodingPlan.changed(a,b,8,8),new int[]{2,2,6,6}));
        b[0]=0xffaaaaaa;check(Arrays.equals(StudioEncodingPlan.changed(a,b,8,8),new int[]{0,0,8,8}));
        for(int fps:StudioEncodingPlan.USER_RATES)if(fps>0){for(long ms:new long[]{100,111,999,1000,3333,10000}){
            List<Long> times=StudioMath.times(0,ms,fps,1);int sum=0;
            for(int i=0;i<times.size();i++){int d=StudioMath.frameDuration((int)ms,i,times.size());check(d>=8);sum+=d;}check(sum==ms);
        }}
        if(args.length==4){
            byte[] base=Files.readAllBytes(Paths.get(args[0])),blue=Files.readAllBytes(Paths.get(args[1])),clear=Files.readAllBytes(Paths.get(args[2]));
            List<AnimatedWebp.Frame> frames=Arrays.asList(new AnimatedWebp.Frame(base,0,0,512,512,100),new AnimatedWebp.Frame(blue,64,80,16,16,200),new AnimatedWebp.Frame(clear,64,80,16,16,300));
            byte[] mux=AnimatedWebp.muxFrames(frames,false);MediaChecks.check("fixture.webp",mux);Files.write(Paths.get(args[3]),mux);
        }
        System.out.println("StudioEncodingPlan: "+count+" assertions passed");
    }
}
