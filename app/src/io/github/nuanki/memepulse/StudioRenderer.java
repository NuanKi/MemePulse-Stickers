package io.github.nuanki.memepulse;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.os.Build;
import java.io.*;
import java.util.*;

final class StudioRenderer implements AutoCloseable {
    final MediaMetadataRetriever retriever=new MediaMetadataRetriever();
    final int width,height;final long duration;final int nativeFps;
    StudioRenderer(File source)throws Exception{
        try{retriever.setDataSource(source.getAbsolutePath());
            int w=Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)),h=Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            String rot=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);boolean swap="90".equals(rot)||"270".equals(rot);
            width=swap?h:w;height=swap?w:h;duration=Long.parseLong(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));int rate=30;
            if(Build.VERSION.SDK_INT>=28)try{rate=Math.max(1,Math.min(120,Math.round(Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT))*1000f/duration)));}catch(Exception ignored){}
            try{rate=Math.max(1,Math.min(120,Math.round(Float.parseFloat(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)))));}catch(Exception ignored){}
            nativeFps=rate;if(width<1||height<1||duration<100)throw new IOException("Video inválido o demasiado corto");
        }catch(Exception e){try{retriever.release();}catch(Exception ignored){}throw e;}
    }
    Bitmap sourceFrame(long ms,int maximum)throws IOException{
        if(Thread.interrupted())throw new IOException("Cancelado");long time=Math.max(0,Math.min(duration-1,ms))*1000;
        Bitmap b;
        if(Build.VERSION.SDK_INT>=27){float k=Math.min(1,maximum/(float)Math.max(width,height));b=retriever.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST,Math.max(1,Math.round(width*k)),Math.max(1,Math.round(height*k)));}
        else b=retriever.getFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST);
        if(b==null)throw new IOException("No se pudo leer un fotograma");return b;
    }
    Bitmap render(StudioProject p,long time,int resolution)throws IOException{
        Bitmap src=sourceFrame(p.visualTime(time),decodeMaximum(p));
        try{return transform(src,p,resolution);}finally{src.recycle();}
    }
    int decodeMaximum(StudioProject p){
        float cw=Math.max(1,width*(100-p.left-p.right)/100f),ch=Math.max(1,height*(100-p.top-p.bottom)/100f);
        float scale=p.fill?Math.max(512/cw,512/ch):Math.min(512/cw,512/ch);
        return Math.min(Math.max(width,height),Math.max(1024,(int)Math.ceil(Math.max(width,height)*Math.min(1,scale*1.5f))));
    }
    Bitmap renderAt(StudioProject p,long visual)throws IOException{
        Bitmap src=sourceFrame(visual,decodeMaximum(p));try{return transform(src,p,512);}finally{src.recycle();}
    }
    static Bitmap transform(Bitmap src,StudioProject p,int resolution){
        Bitmap out=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Rect crop=new Rect(src.getWidth()*p.left/100,src.getHeight()*p.top/100,src.getWidth()*(100-p.right)/100,src.getHeight()*(100-p.bottom)/100);
        if(crop.width()<1||crop.height()<1)throw new IllegalArgumentException("Recorte demasiado pequeño");
        float[] f=StudioMath.fit(crop.width(),crop.height(),p.fill,p.anchorX,p.anchorY);
        RectF target=new RectF(f[0],f[1],f[2],f[3]);c.drawBitmap(src,crop,target,paint);
        if(!p.text.trim().isEmpty()){
            paint.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));paint.setTextSize(42);paint.setTextAlign(Paint.Align.CENTER);
            String[] lines=p.text.trim().split("\\n",5);float y=475-(lines.length-1)*46;
            for(String line:lines){paint.setTextSize(Math.min(42,42*470/Math.max(1,paint.measureText(line))));paint.setColor(Color.BLACK);paint.setStrokeWidth(6);paint.setStyle(Paint.Style.STROKE);c.drawText(line,256,y,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawText(line,256,y,paint);y+=46;}
        }
        return out;
    }
    static byte[] compress(Bitmap b,int q)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        Bitmap.CompressFormat format=Build.VERSION.SDK_INT>=30?Bitmap.CompressFormat.WEBP_LOSSY:Bitmap.CompressFormat.WEBP;
        if(!b.compress(format,q,out))throw new IOException("No se pudo comprimir WebP");return out.toByteArray();
    }
    interface Progress{void update(String message,int completed,int total);}
    static final class Result{
        final byte[] image,sound;final int fps,duration,quality,frames;
        Result(byte[] i,byte[] s,int f,int d,int q,int n){image=i;sound=s;fps=f;duration=d;quality=q;frames=n;}
    }
    static final class Variant {
        final int quality;int bytes=StudioEncodingPlan.HEADER;List<AnimatedWebp.Frame> frames=new ArrayList<>();
        Variant(int q){quality=q;}
        void add(AnimatedWebp.Frame f)throws IOException{
            if(frames==null)return;bytes+=AnimatedWebp.size(f);
            if(bytes>StudioEncodingPlan.LIMIT){frames=null;return;}frames.add(f);
        }
        void extend(int ms){if(frames!=null&&!frames.isEmpty())frames.get(frames.size()-1).ms+=ms;}
        byte[] finish()throws IOException{
            if(frames==null)return null;
            if(frames.size()==1){AnimatedWebp.Frame f=frames.get(0);int ms=f.ms/2;f.ms-=ms;add(new AnimatedWebp.Frame(f.data,f.x,f.y,f.w,f.h,ms));}
            if(frames==null||frames.size()<2)return null;
            byte[] out=AnimatedWebp.muxFrames(frames,false);return out.length<=StudioEncodingPlan.LIMIT?out:null;
        }
    }
    static final class Candidate{
        final byte[] bytes;final int rate,quality,frames,lowSize;final List<Long> times;final List<Integer> durations;
        Candidate(byte[] b,int r,int q,int n,int low,List<Long> t,List<Integer> d){bytes=b;rate=r;quality=q;frames=n;lowSize=low;times=t;durations=d;}
    }
    void checkCancelled()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("Cancelado");}
    // Changes are measured on clean 512px source frames, never on compressed or downscaled output.
    static int[] pixels(Bitmap b){int[] p=new int[512*512];b.getPixels(p,0,512,0,0,512,512);return p;}
    static Bitmap patch(Bitmap b,int[] r){return r[0]==0&&r[1]==0&&r[2]==512&&r[3]==512?b:Bitmap.createBitmap(b,r[0],r[1],r[2],r[3]);}
    double estimate(StudioProject p,int rate,Progress progress)throws IOException{
        long span=p.end-p.start;int quality=StudioEncodingPlan.qualities(p.quality,p.fps)[0];long step=Math.max(1,Math.round(1000f*p.speed/rate));
        double total=0;int count=0;
        for(int i=0;i<6;i++){
            checkCancelled();progress.update("Analizando movimiento y calidad",i+1,6);
            long t=Math.min(p.end-1,p.start+span*(2*i+1)/12),before=Math.max(p.start,t-step);
            Bitmap a=renderAt(p,p.visualTime(before,rate)),b=null;
            try{
                b=renderAt(p,p.visualTime(t,rate));int[] rect=StudioEncodingPlan.changed(pixels(a),pixels(b),512,512);
                if(rect!=null){Bitmap piece=patch(b,rect);try{AnimatedWebp.Frame f=new AnimatedWebp.Frame(compress(piece,quality),rect[0],rect[1],rect[2],rect[3],16);total+=AnimatedWebp.size(f);}finally{if(piece!=b)piece.recycle();}}
                count++;
            }finally{a.recycle();if(b!=null)b.recycle();}
        }
        return Math.max(24,total/Math.max(1,count));
    }
    Candidate encode(StudioProject p,int rate,int[] levels,Progress progress)throws IOException{
        int ms=p.duration();List<Long> all=StudioMath.times(p.start,p.end,rate,p.speed),kept=new ArrayList<>();List<Integer> ds=new ArrayList<>();
        for(int i=0;i<all.size();i++)if(!p.dropped(all.get(i),rate)){kept.add(all.get(i));ds.add(StudioMath.frameDuration(ms,i,all.size()));}
        if(kept.size()<2)return null;
        Variant[] variants=new Variant[levels.length];for(int i=0;i<levels.length;i++)variants[i]=new Variant(levels[i]);
        int[] previous=null;long prevVisual=-1;int totalFrames=0;
        for(int i=0;i<kept.size();i++){
            checkCancelled();progress.update("Codificando a "+rate+" fps · 512 × 512",i+1,kept.size());
            long visual=p.visualTime(kept.get(i),rate);int dt=ds.get(i);
            if(previous!=null&&prevVisual==visual){for(Variant v:variants)v.extend(dt);continue;}
            Bitmap b=renderAt(p,visual);
            try{
                int[] current=pixels(b);int[] rect=StudioEncodingPlan.changed(previous,current,512,512);
                previous=current;prevVisual=visual;
                if(rect==null){for(Variant v:variants)v.extend(dt);continue;}
                Bitmap piece=patch(b,rect);
                try{
                    for(Variant v:variants){checkCancelled();if(v.frames==null)continue;
                        byte[] bytes=compress(piece,v.quality);v.add(new AnimatedWebp.Frame(bytes,rect[0],rect[1],rect[2],rect[3],dt));}
                }finally{if(piece!=b)piece.recycle();}
                totalFrames++;
            }finally{b.recycle();}
            boolean alive=false;for(Variant v:variants)alive|=v.frames!=null;
            if(!alive)return null;
        }
        int lowSize=variants[0].bytes;
        for(int i=variants.length-1;i>=0;i--){
            checkCancelled();Variant v=variants[i];byte[] result=v.finish();
            if(result!=null){return new Candidate(result,rate,v.quality,Math.max(2,totalFrames),lowSize,kept,ds);}
        }
        return null;
    }
    Candidate prepareImage(StudioProject p,Progress progress,int rateHint)throws Exception{
        int ms=p.duration();if(ms<100||ms>10000)throw new IOException("Selecciona entre 0.1 y 10 segundos de resultado");
        List<Integer> rates=StudioEncodingPlan.rates(p.fps,nativeFps,p.speed);int[] qualities=StudioEncodingPlan.qualities(p.quality,p.fps);
        int hinted=rates.indexOf(rateHint);int initialIndex=rates.size()==1?0:hinted>=0?hinted:StudioEncodingPlan.startIndex(rates,ms,estimate(p,rates.get(0),progress));
        Candidate best=null;
        for(int i=initialIndex;i<rates.size();i++){
            checkCancelled();int rate=rates.get(i);
            progress.update("Optimizando "+rate+" fps",0,0);
            Candidate result=encode(p,rate,qualities,progress);
            if(result!=null){best=result;
                // FPS is the primary automatic objective; choose quality only once a rate fits.
                // Check faster nearby rates when their size at minimum quality is plausible.
                if(p.fps==0&&i==initialIndex){
                    int current=i;
                    for(int trial=0;trial<StudioEncodingPlan.MAX_UPWARD_TRIALS&&current>0;trial++){
                        checkCancelled();int fasterRate=rates.get(current-1);
                        if(!StudioEncodingPlan.tryFaster(best.lowSize,best.rate,fasterRate))break;
                        progress.update("Probando mayor fluidez: "+fasterRate+" fps",0,0);
                        Candidate faster=encode(p,fasterRate,qualities,progress);
                        if(faster==null)break;
                        if(StudioEncodingPlan.prefer(faster.rate,faster.quality,best.rate,best.quality))best=faster;
                        current--;
                    }
                }
                break;
            }
        }
        if(best==null)throw new IOException(p.fps>0||p.quality>=0?"Los ajustes elegidos no caben en 500 KB sin reducir la resolución. Usa FPS o calidad automáticos, o acorta el clip.":"No cabe en 500 KB con la calidad mínima automática. Acorta el clip o elige una calidad manual menor.");
        return best;
    }
    Result export(StudioStore store,StudioProject p,Candidate prepared,int rateHint,Progress progress)throws Exception{
        Candidate best=prepared!=null?prepared:prepareImage(p,progress,rateHint);
        byte[] webp=best.bytes;int finalFps=best.rate;List<Long> timeList=best.times;List<Integer> durationList=best.durations;
        MediaChecks.check("sticker.webp",webp);int actual=0;for(int d:durationList)actual+=d;byte[] audio=null;
        if(!p.mute){
            progress.update("Preparando audio…",0,0);
            File source=store.source(p.audio.isEmpty()?p.source:p.audio);long astart=p.audio.isEmpty()?p.start:p.audioStart;
            // Keep sound in sync when timeline frames are deleted, then apply speed/normalization.
            short[] pcm=StudioAudio.decode(source,astart,astart+(p.end-p.start));
            if(pcm!=null){
                if(!p.deleted.isEmpty()){
                    short[] shortened=new short[Math.max(1,Math.round(actual*p.speed*48))];int j=0;
                    for(int i=0;i<timeList.size();i++){int begin=(int)((timeList.get(i)-p.start)*48);int n=Math.round(durationList.get(i)*p.speed*48);for(int k=0;k<n&&j<shortened.length;k++,j++)if(begin+k<pcm.length)shortened[j]=pcm[begin+k];}
                    pcm=shortened;
                }
                // Limit slightly under 10s to allow encoder framing/padding.
                audio=StudioAudio.encode(StudioAudio.process(pcm,p,Math.min(actual,9950)),File.createTempFile("studio-sound-",".opus",store.context.getCacheDir()));
            }
        }
        return new Result(webp,audio,finalFps,actual,best.quality,best.frames);
    }
    @Override public void close(){try{retriever.release();}catch(Exception ignored){}}
}
