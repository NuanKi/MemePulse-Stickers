package io.github.nuanki.memepulse;
import java.io.*;
import java.util.*;
/** Builds standard RIFF animation from individually compressed, full-canvas WebP frames. */
final class AnimatedWebp {
    static void le(ByteArrayOutputStream o,long v,int n){for(int i=0;i<n;i++)o.write((int)(v>>(8*i))&255);}
    static void tag(ByteArrayOutputStream o,String s){for(int i=0;i<s.length();i++)o.write(s.charAt(i));}
    static int le(byte[] b,int p){return (b[p]&255)|((b[p+1]&255)<<8)|((b[p+2]&255)<<16)|((b[p+3]&255)<<24);}
    static String tag(byte[] b,int p){return new String(b,p,4,java.nio.charset.StandardCharsets.US_ASCII);}
    static void chunk(ByteArrayOutputStream o,String t,byte[] b){tag(o,t);le(o,b.length,4);o.write(b,0,b.length);if((b.length&1)!=0)o.write(0);}
    static byte[] frame(byte[] b,int ms)throws IOException{
        if(b.length<20||!tag(b,0).equals("RIFF")||!tag(b,8).equals("WEBP")||ms<8)throw new IOException("Frame inválido");
        ByteArrayOutputStream o=new ByteArrayOutputStream();
        le(o,0,3);le(o,0,3);le(o,511,3);le(o,511,3);le(o,ms,3);o.write(3); // dispose to transparent, don't blend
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
    static boolean alpha(byte[] b)throws IOException{
        for(int p=12;p+8<=b.length;){int n=le(b,p+4);long next=p+8L+n+(n&1);if(n<0||next>b.length)throw new IOException("WebP inválido");String t=tag(b,p);if(t.equals("ALPH")||(t.equals("VP8L")&&n>=5&&(b[p+12]&0x10)!=0))return true;p=(int)next;}return false;
    }
    static byte[] mux(List<byte[]> images,List<Integer> durations)throws IOException{
        if(images.size()<2||images.size()!=durations.size())throw new IOException("Se necesitan dos fotogramas");
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        tag(body,"WEBP");ByteArrayOutputStream x=new ByteArrayOutputStream();boolean transparent=false;for(byte[] image:images)transparent|=alpha(image);x.write(transparent?0x12:0x02);le(x,0,3);le(x,511,3);le(x,511,3);chunk(body,"VP8X",x.toByteArray());
        chunk(body,"ANIM",new byte[6]);
        for(int i=0;i<images.size();i++)chunk(body,"ANMF",frame(images.get(i),durations.get(i)));
        ByteArrayOutputStream out=new ByteArrayOutputStream();tag(out,"RIFF");le(out,body.size(),4);body.writeTo(out);return out.toByteArray();
    }
}
