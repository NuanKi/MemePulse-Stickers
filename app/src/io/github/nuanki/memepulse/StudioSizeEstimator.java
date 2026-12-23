package io.github.nuanki.memepulse;

import android.graphics.Bitmap;
import java.io.*;
import java.util.*;

/**
 * Samples the exact post-crop WebP frame pipeline. Cache decoded patches by rate, so changing
 * quality requires only re-compressing small samples instead of decoding the video again.
 * All methods are used from a single background executor.
 */
final class StudioSizeEstimator implements AutoCloseable {
    static final int SAMPLE_COUNT=12,MAX_RATES=3;
    final File source;final StudioProject base;
    final LinkedHashMap<Integer,Sample> cache=new LinkedHashMap<>(4,.75f,true);
    StudioSizeEstimator(File f,StudioProject p){source=f;base=p.copy();}
    static final class Forecast {
        final int rate,quality,recommendRate;final StudioSizeMath.Band band;
        Forecast(int r,int q,StudioSizeMath.Band b,int rec){rate=r;quality=q;band=b;recommendRate=rec;}
    }
    static final class Patch {
        final Bitmap bitmap;final int[] rect;final int weight;
        Patch(Bitmap b,int[] r,int w){bitmap=b;rect=r;weight=w;}
        int size(int q)throws IOException{
            if(bitmap==null)return 0;
            return AnimatedWebp.size(new AnimatedWebp.Frame(StudioRenderer.compress(bitmap,q),rect[0],rect[1],rect[2],rect[3],16));
        }
        void close(){if(bitmap!=null&&!bitmap.isRecycled())bitmap.recycle();}
    }
    static final class Sample implements AutoCloseable {
        final int count;final Patch first;final List<Patch> transitions;final Map<Integer,StudioSizeMath.Band> bands=new HashMap<>();final Map<Integer,Integer> firstBytes=new HashMap<>();
        Sample(int n,Patch f,List<Patch> s){count=n;first=f;transitions=s;}
        StudioSizeMath.Band at(int q)throws IOException{
            StudioSizeMath.Band cached=bands.get(q);if(cached!=null)return cached;
            check();int start=first.size(q);int[] sizes=new int[transitions.size()],weights=new int[sizes.length];
            for(int i=0;i<sizes.length;i++){check();sizes[i]=transitions.get(i).size(q);weights[i]=transitions.get(i).weight;}
            StudioSizeMath.Band b=StudioSizeMath.band(start,sizes,weights);bands.put(q,b);firstBytes.put(q,start);return b;
        }
        @Override public void close(){first.close();for(Patch p:transitions)p.close();}
    }
    static void check()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("Cancelado");}
    List<Long> times(int rate){List<Long> kept=new ArrayList<>();for(long t:StudioMath.times(base.start,base.end,rate,base.speed))if(!base.dropped(t,rate))kept.add(t);return kept;}
    Sample sample(int rate,StudioRenderer.Progress report)throws IOException{
        Sample hit=cache.get(rate);if(hit!=null)return hit;
        List<Long> times=times(rate);if(times.size()<2)throw new IOException("Conserva al menos dos fotogramas.");
        List<int[]> points=StudioSizeMath.samples(times.size(),SAMPLE_COUNT);
        List<Patch> patches=new ArrayList<>();Patch first=null;int step=0;
        try(StudioRenderer rr=new StudioRenderer(source)){
            check();report.update("Analizando fotogramas",0,points.size()+1);
            Bitmap firstFrame=rr.renderAt(base,base.visualTime(times.get(0),rate));first=new Patch(firstFrame,new int[]{0,0,512,512},1);
            report.update("Analizando fotogramas",++step,points.size()+1);
            for(int[] point:points){
                check();long before=base.visualTime(times.get(point[0]-1),rate),after=base.visualTime(times.get(point[0]),rate);
                if(before==after){patches.add(new Patch(null,null,point[1]));}
                else{
                    Bitmap prev=rr.renderAt(base,before),current=null;
                    try{
                        current=rr.renderAt(base,after);int[] rect=StudioEncodingPlan.changed(StudioRenderer.pixels(prev),StudioRenderer.pixels(current),512,512);
                        if(rect==null)patches.add(new Patch(null,null,point[1]));
                        else{
                            Bitmap piece=StudioRenderer.patch(current,rect);
                            patches.add(new Patch(piece,rect,point[1]));
                            if(piece==current)current=null; // ownership transferred to cache
                        }
                    }finally{prev.recycle();if(current!=null)current.recycle();}
                }
                report.update("Analizando fotogramas",++step,points.size()+1);
            }
            Sample s=new Sample(times.size(),first,patches);cache.put(rate,s);
            if(cache.size()>MAX_RATES){Iterator<Sample> it=cache.values().iterator();Sample old=it.next();it.remove();old.close();}
            return s;
        }catch(Exception e){if(first!=null)first.close();for(Patch p:patches)p.close();if(e instanceof IOException)throw (IOException)e;throw new IOException(e.getMessage(),e);}
    }
    Forecast bestAt(Sample s,int rate,int requestedQ,int requestedRate)throws IOException{
        int[] levels=StudioEncodingPlan.qualities(requestedQ,requestedRate);
        StudioSizeMath.Band smallest=null;int smallestQ=levels[0];Forecast maybe=null;
        for(int i=levels.length-1;i>=0;i--){
            int q=levels[i];StudioSizeMath.Band b=s.at(q);smallest=b;smallestQ=q;
            if(b.safe())return new Forecast(rate,q,b,rate);
            if(maybe==null&&b.fits())maybe=new Forecast(rate,q,b,rate);
        }
        if(maybe!=null)return maybe;
        return new Forecast(rate,smallestQ,smallest,rate);
    }
    int recommend(Sample sample,Forecast plan,List<Integer> rates)throws IOException{
        int first=sample.firstBytes.get(plan.quality);
        for(int r:rates)if(StudioSizeMath.scaled(plan.band,first,sample.count,times(r).size())<=StudioEncodingPlan.LIMIT)return r;
        return rates.get(rates.size()-1);
    }
    Forecast forecast(int requestedRate,int requestedQ,StudioRenderer.Progress report)throws IOException{
        if(base.duration()<100||base.duration()>10000)throw new IOException("Selecciona entre 0.1 y 10 segundos.");
        List<Integer> allowed=StudioEncodingPlan.rates(requestedRate,base.sourceFps,base.speed);
        if(requestedRate>0){
            Sample s=sample(allowed.get(0),report);Forecast f=bestAt(s,allowed.get(0),requestedQ,requestedRate);
            int rec=f.band.fits()?f.rate:recommend(s,f,StudioEncodingPlan.rates(0,base.sourceFps,base.speed));
            return new Forecast(f.rate,f.quality,f.band,rec);
        }
        // Use one high-rate sample to pick a candidate, then sample that exact candidate rate.
        int high=allowed.get(0);Sample top=sample(high,report);int floor=StudioEncodingPlan.qualities(requestedQ,0)[0];
        StudioSizeMath.Band baseBand=top.at(floor);int idx=0;
        for(int i=0;i<allowed.size();i++){idx=i;if(StudioSizeMath.scaled(baseBand,top.firstBytes.get(floor),top.count,times(allowed.get(i)).size())<=StudioEncodingPlan.LIMIT)break;}
        Forecast result=null;
        // Keep automatic analysis bounded: exact verification is available for borderline cases.
        for(int pass=0;pass<3;pass++){
            int r=allowed.get(idx);Sample s=sample(r,report);result=bestAt(s,r,requestedQ,0);
            if(result.band.fits()){
                // If the first estimate was conservative, verify a faster candidate at its actual sample rate.
                // This keeps the estimate and the final FPS-first encoder aligned without excessive decoding.
                if(pass==0&&idx>0){
                    int faster=allowed.get(idx-1);
                    StudioSizeMath.Band minimum=s.at(floor);
                    if(StudioEncodingPlan.tryFaster((int)Math.min(Integer.MAX_VALUE,minimum.bytes),r,faster)){
                        Sample up=sample(faster,report);Forecast quicker=bestAt(up,faster,requestedQ,0);
                        if(quicker.band.fits()&&StudioEncodingPlan.prefer(quicker.rate,quicker.quality,result.rate,result.quality))return quicker;
                    }
                }
                return result;
            }
            if(idx==allowed.size()-1)return result;
            int next=idx+1;int predicted=recommend(s,result,allowed);
            int pi=allowed.indexOf(predicted);idx=Math.min(allowed.size()-1,Math.max(next,pi));
        }
        return result;
    }
    @Override public void close(){for(Sample s:cache.values())s.close();cache.clear();}
}
