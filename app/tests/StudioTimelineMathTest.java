package io.github.nuanki.memepulse;
public final class StudioTimelineMathTest {
    static int count;
    static void check(boolean ok){count++;if(!ok)throw new AssertionError("Timeline check "+count);}
    public static void main(String[] args){
        check(StudioTimelineMath.span(60000,12000)==12000);
        check(StudioTimelineMath.span(60000,1)==350);
        check(StudioTimelineMath.span(200,12000)==200);
        check(StudioTimelineMath.offset(60000,12000,58000)==48000);
        check(StudioTimelineMath.offset(60000,12000,-200)==0);
        check(StudioTimelineMath.offset(60000,12000,28000)==28000);
        check(StudioTimelineMath.clamp(5200,0,4900)==4900);
        check(StudioTimelineMath.clamp(0,6100,60000)==6100);
        for(long span:new long[]{350,1000,2000,12000,60536,120000,600000})for(float width:new float[]{240,320,480,720}){
            long step=StudioTimelineMath.tick(span,width);check(step>0);check(span/(double)step<=width/60+1);
            long offset=StudioTimelineMath.offset(600000,span,600000);check(offset>=0&&offset+span<=600000);
        }
        System.out.println("StudioTimeline: "+count+" assertions passed");
    }
}
