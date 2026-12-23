package io.github.nuanki.memepulse;
import java.io.IOException;
/** Basic structure and WhatsApp limits; no decoder required for these checks. */
final class MediaChecks {
    private static boolean tag(byte[] d,int p,String s){if(p<0||p+s.length()>d.length)return false;for(int i=0;i<s.length();i++)if((d[p+i]&255)!=s.charAt(i))return false;return true;}
    private static long le(byte[] d,int p,int n){long v=0;for(int i=n-1;i>=0;i--)v=(v<<8)|(d[p+i]&255L);return v;}
    private static long be(byte[] d,int p,int n){long v=0;for(int i=0;i<n;i++)v=(v<<8)|(d[p+i]&255L);return v;}
    static void check(String name,byte[] d)throws IOException{
        if(name.endsWith(".png")){
            if(d.length<33||be(d,0,4)!=0x89504e47L||be(d,4,4)!=0x0d0a1a0aL||!tag(d,12,"IHDR")||be(d,16,4)!=96||be(d,20,4)!=96||d.length>50000)throw new IOException("Invalid tray PNG");
            return;
        }
        if(name.endsWith(".webp")){
            if(d.length<30||d.length>500000||!tag(d,0,"RIFF")||!tag(d,8,"WEBP")||le(d,4,4)+8!=d.length)throw new IOException("Invalid WebP");
            int p=12,frames=0;long duration=0;boolean canvas=false,anim=false;
            while(p+8<=d.length){
                long n=le(d,p+4,4),next=p+8+n+(n&1);if(next>d.length||next<=p)throw new IOException("Invalid WebP chunk");
                if(tag(d,p,"VP8X")){if(n!=10||le(d,p+12,3)+1!=512||le(d,p+15,3)+1!=512)throw new IOException("Invalid canvas");canvas=true;}
                if(tag(d,p,"ANIM"))anim=true;
                if(tag(d,p,"ANMF")){if(n<16)throw new IOException("Invalid frame");long x=le(d,p+8,3)*2,y=le(d,p+11,3)*2,w=le(d,p+14,3)+1,h=le(d,p+17,3)+1;if(x+w>512||y+h>512)throw new IOException("Frame exceeds canvas");long ms=le(d,p+20,3);if(ms<8)throw new IOException("Frame too short");frames++;duration+=ms;}
                p=(int)next;
            }
            if(!canvas||!anim||frames<2||duration>10000||p!=d.length)throw new IOException("Invalid animation");
            return;
        }
        if(name.endsWith(".opus")){
            if(d.length<40||d.length>256000||!tag(d,0,"OggS"))throw new IOException("Invalid Opus");
            int p=0;long granule=0;int preskip=-1;
            while(p+27<=d.length){
                if(!tag(d,p,"OggS"))throw new IOException("Invalid Ogg page");
                int segments=d[p+26]&255,start=p+27+segments;if(start>d.length)throw new IOException("Invalid Ogg");
                int length=0;for(int j=0;j<segments;j++)length+=d[p+27+j]&255;
                if(start+length>d.length)throw new IOException("Invalid Ogg length");
                if(p==0&&length>=19&&tag(d,start,"OpusHead"))preskip=(int)le(d,start+10,2);
                long g=le(d,p+6,8);if(g>=0)granule=Math.max(granule,g);
                p=start+length;
            }
            if(p!=d.length||preskip<0||granule<=preskip||granule-preskip>480000)throw new IOException("Opus duration exceeds limit");
            return;
        }
        throw new IOException("Unsupported media");
    }
}
