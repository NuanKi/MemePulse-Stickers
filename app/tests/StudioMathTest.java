package io.github.nuanki.memepulse;
import java.util.*;
import java.nio.file.*;
public final class StudioMathTest {
    static int count;
    static void check(boolean ok){count++;if(!ok)throw new AssertionError("Studio assertion "+count);}
    static void eq(float a,float b){check(Math.abs(a-b)<.001);}
    public static void main(String[] args)throws Exception{
        float[] a=StudioMath.fit(1080,1920,false,.5f,.5f);eq(a[0],112);eq(a[1],0);eq(a[2],400);eq(a[3],512);
        float[] b=StudioMath.fit(1080,1920,true,.5f,.5f);eq(b[0],0);eq(b[2],512);check(b[1]<0&&b[3]>512);
        float[] c=StudioMath.fit(1920,1080,true,0,0);eq(c[0],0);eq(c[1],0);eq(c[3],512);check(c[2]>512);
        float[] d=StudioMath.fit(1920,1080,true,1,1);eq(d[2],512);check(d[0]<0);
        check(StudioMath.duration(1000,5000,2f)==2000);
        List<Long> t=StudioMath.times(0,10000,15,1);check(t.size()==150);check(t.get(0)==0&&t.get(149)<10000);
        int total=0;for(int i=0;i<150;i++){int n=StudioMath.frameDuration(10000,i,150);check(n>=8);total+=n;}check(total==10000);
        byte[] transparent=Base64.getDecoder().decode("UklGRiwAAABXRUJQVlA4TB8AAAAv/8F/EAcQEREQCCT7e89QRP8z/vOf//znP//5z/8BAA==");
        byte[] red=Base64.getDecoder().decode("UklGRiwAAABXRUJQVlA4TCAAAAAv/8F/AAcQ/Y/+BwQCyf7eMxTR/4z//Oc///nPf/7zfw==");
        byte[] mux=AnimatedWebp.mux(Arrays.asList(transparent,red),Arrays.asList(333,667));MediaChecks.check("test.webp",mux);check(AnimatedWebp.tag(mux,8).equals("WEBP"));check(AnimatedWebp.le(mux,4)+8==mux.length);
        if(args.length>0)Files.write(Paths.get(args[0]),mux);
        System.out.println("Studio: "+count+" assertions passed (fit/fill, timeline, valid animated WebP)");
    }
}
