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
        Bitmap src=sourceFrame(p.visualTime(time),Math.max(640,resolution*2));
        try{return transform(src,p,resolution);}finally{src.recycle();}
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
        if(resolution<512){Bitmap small=Bitmap.createScaledBitmap(out,resolution,resolution,true);Bitmap scaled=Bitmap.createScaledBitmap(small,512,512,true);small.recycle();out.recycle();return scaled;}return out;
    }
    static byte[] compress(Bitmap b,int q)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        Bitmap.CompressFormat format=Build.VERSION.SDK_INT>=30?Bitmap.CompressFormat.WEBP_LOSSY:Bitmap.CompressFormat.WEBP;
        if(!b.compress(format,q,out))throw new IOException("No se pudo comprimir WebP");return out.toByteArray();
    }
    interface Progress{void update(String message);}
    static final class Result{final byte[] image,sound;final int fps,duration;Result(byte[] i,byte[] s,int f,int d){image=i;sound=s;fps=f;duration=d;}}
    Result export(StudioStore store,StudioProject p,Progress progress)throws Exception{
        int ms=p.duration();if(ms<100||ms>10000)throw new IOException("Selecciona entre 0.1 y 10 segundos de resultado");
        byte[] webp=null;int finalFps=0;List<Long> timeList=null;List<Integer> durationList=null;
        int[] rates={p.fps,Math.min(p.fps,12),Math.min(p.fps,8),Math.min(p.fps,5),Math.min(p.fps,3)};
        int prev=0;
        for(int fps:rates){if(fps==prev)continue;prev=fps;List<Long> times=StudioMath.times(p.start,p.end,fps,p.speed);List<Integer> ds=new ArrayList<>();List<byte[]> frames=new ArrayList<>();List<Long> kept=new ArrayList<>();
            for(int i=0;i<times.size();i++)if(!p.dropped(times.get(i))){kept.add(times.get(i));ds.add(StudioMath.frameDuration(ms,i,times.size()));}
            if(kept.size()<2)throw new IOException("Conserva al menos dos fotogramas");
            int budget=(499000-40*kept.size())/kept.size();boolean fits=true;
            for(int i=0;i<kept.size();i++){
                progress.update("Convirtiendo · "+fps+" fps · "+(i+1)+"/"+kept.size());
                Bitmap b=render(p,kept.get(i),512);
                try{
                    byte[] best=null;
                    for(int resolution:new int[]{512,384,256,160,96}){
                        Bitmap sample=b;if(resolution!=512){Bitmap small=Bitmap.createScaledBitmap(b,resolution,resolution,true);sample=Bitmap.createScaledBitmap(small,512,512,true);small.recycle();}
                        try{byte[] low=compress(sample,0);if(low.length>budget)continue;best=low;int lo=1,hi=88,tries=0;while(lo<=hi&&tries++<5){int q=(lo+hi)/2;byte[] candidate=compress(sample,q);if(candidate.length<=budget){best=candidate;lo=q+1;}else hi=q-1;}}finally{if(sample!=b)sample.recycle();}
                        if(best!=null)break;
                    }
                    if(best==null){fits=false;break;}frames.add(best);
                }finally{b.recycle();}
            }
            if(fits){byte[] candidate=AnimatedWebp.mux(frames,ds);if(candidate.length<=500000){webp=candidate;finalFps=fps;timeList=kept;durationList=ds;break;}}
        }
        if(webp==null)throw new IOException("No se pudo ajustar a 500 KB; acorta el clip o reduce los fps.");
        MediaChecks.check("sticker.webp",webp);int actual=0;for(int d:durationList)actual+=d;byte[] audio=null;
        if(!p.mute){
            progress.update("Preparando audio…");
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
        return new Result(webp,audio,finalFps,actual);
    }
    @Override public void close(){try{retriever.release();}catch(Exception ignored){}}
}
