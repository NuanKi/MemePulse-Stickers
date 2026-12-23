package io.github.nuanki.memepulse;
import java.io.*;
import java.util.*;
/** Builds RIFF animation; partial frames replace only their changed rectangle without disposal. */
final class AnimatedWebp {
    static void le(ByteArrayOutputStream o,long v,int n){for(int i=0;i<n;i++)o.write((int)(v>>(8*i))&255);}
    static void tag(ByteArrayOutputStream o,String s){for(int i=0;i<s.length();i++)o.write(s.charAt(i));}
    static int le(byte[] b,int p){return (b[p]&255)|((b[p+1]&255)<<8)|((b[p+2]&255)<<16)|((b[p+3]&255)<<24);}
    static String tag(byte[] b,int p){return new String(b,p,4,java.nio.charset.StandardCharsets.US_ASCII);}
    static void chunk(ByteArrayOutputStream o,String t,byte[] b){tag(o,t);le(o,b.length,4);o.write(b,0,b.length);if((b.length&1)!=0)o.write(0);}
    static final class Frame {
        final byte[] data;final int x,y,w,h;int ms;
        Frame(byte[] data,int x,int y,int w,int h,int ms){this.data=data;this.x=x;this.y=y;this.w=w;this.h=h;this.ms=ms;}
    }
    static byte[] frame(byte[] b,int ms)throws IOException{return frame(new Frame(b,0,0,512,512,ms),true);}
    static byte[] frame(Frame f,boolean legacy)throws IOException{
        byte[] b=f.data;
        if(b.length<20||!tag(b,0).equals("RIFF")||!tag(b,8).equals("WEBP")||f.ms<8||f.ms>10000||f.x<0||f.y<0||(f.x&1)!=0||(f.y&1)!=0||f.w<1||f.h<1||f.x+f.w>512||f.y+f.h>512)throw new IOException("Frame inválido");
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        le(o,f.x/2,3);le(o,f.y/2,3);le(o,f.w-1,3);le(o,f.h-1,3);le(o,f.ms,3);o.write(legacy?3:2); // replace, retain canvas
        boolean image=false;
        for(int p=12;p+8<=b.length;){
            String t=tag(b,p);int n=le(b,p+4);long next=p+8L+n+(n&1);
            if(n<0||next>b.length)throw new IOException("WebP inválido");
            if(t.equals("ALPH")||t.equals("VP8 ")||t.equals("VP8L")){
                o.write(b,p,(int)next-p);if(!t.equals("ALPH"))image=true;
            }
            p=(int)next;
        }
        if(!image)throw new IOException("No hay imagen WebP");
        return o.toByteArray();
    }
    static int size(Frame f)throws IOException{return 8+frame(f,false).length;}
    static boolean alpha(byte[] b)throws IOException{
        for(int p=12;p+8<=b.length;){int n=le(b,p+4);long next=p+8L+n+(n&1);if(n<0||next>b.length)throw new IOException("WebP inválido");String t=tag(b,p);if(t.equals("ALPH")||(t.equals("VP8L")&&n>=5&&(b[p+12]&0x10)!=0))return true;p=(int)next;}return false;
    }
    static byte[] mux(List<byte[]> images,List<Integer> durations)throws IOException{
        if(images.size()!=durations.size())throw new IOException("Duraciones inválidas");
        List<Frame> f=new ArrayList<>();for(int i=0;i<images.size();i++)f.add(new Frame(images.get(i),0,0,512,512,durations.get(i)));
        return muxFrames(f,true);
    }
    static byte[] muxFrames(List<Frame> frames,boolean legacy)throws IOException{
        if(frames.size()<2)throw new IOException("Se necesitan dos fotogramas");
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        tag(body,"WEBP");ByteArrayOutputStream x=new ByteArrayOutputStream();boolean transparent=false;for(Frame f:frames)transparent|=alpha(f.data);
        Frame first=frames.get(0);transparent|=first.x!=0||first.y!=0||first.w!=512||first.h!=512;
        x.write(transparent?0x12:0x02);le(x,0,3);le(x,511,3);le(x,511,3);chunk(body,"VP8X",x.toByteArray());
        chunk(body,"ANIM",new byte[6]);
        for(Frame f:frames)chunk(body,"ANMF",frame(f,legacy));
        ByteArrayOutputStream out=new ByteArrayOutputStream();tag(out,"RIFF");le(out,body.size(),4);body.writeTo(out);return out.toByteArray();
    }
}
