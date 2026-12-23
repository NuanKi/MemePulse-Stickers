package io.github.nuanki.memepulse;

import android.media.*;
import android.os.Build;
import java.io.*;
import java.nio.*;

/** Decode source PCM, trim/resample, and encode an Ogg/Opus sound entirely on device. */
final class StudioAudio {
    static final int RATE=48000;
    static int track(MediaExtractor ex){for(int i=0;i<ex.getTrackCount();i++)if(ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/"))return i;return -1;}
    static short[] decode(File source,long startMs,long endMs)throws Exception{
        long span=endMs-startMs;if(span<=0||span>25000)throw new IOException("Intervalo de audio no válido");
        MediaExtractor ex=new MediaExtractor();MediaCodec dec=null;
        short[] dst=new short[(int)(span*48)];boolean written=false;
        try{
            ex.setDataSource(source.getAbsolutePath());int tr=track(ex);if(tr<0)return null;
            MediaFormat format=ex.getTrackFormat(tr);ex.selectTrack(tr);ex.seekTo(startMs*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            dec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));dec.configure(format,null,null,0);dec.start();boolean input=false,done=false;
            int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),encoding=AudioFormat.ENCODING_PCM_16BIT;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=android.os.SystemClock.elapsedRealtime()+45000;
            while(!done){
                if(Thread.interrupted()||android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Se agotó el tiempo al leer el audio");
                if(!input){int i=dec.dequeueInputBuffer(10000);if(i>=0){ByteBuffer b=dec.getInputBuffer(i);int n=ex.readSampleData(b,0);long pts=ex.getSampleTime();if(n<0||pts>endMs*1000+100000){dec.queueInputBuffer(i,0,0,Math.max(0,pts),MediaCodec.BUFFER_FLAG_END_OF_STREAM);input=true;}else{dec.queueInputBuffer(i,0,n,pts,0);ex.advance();}}}
                int o=dec.dequeueOutputBuffer(info,10000);
                if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=dec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;}
                else if(o>=0){
                    ByteBuffer b=dec.getOutputBuffer(o);if(b!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                        int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;if(encoding!=AudioFormat.ENCODING_PCM_FLOAT&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Formato PCM no compatible");
                        b.order(ByteOrder.nativeOrder());int frames=info.size/(bytes*channels);
                        int first=(int)Math.max(0,Math.ceil((info.presentationTimeUs-startMs*1000)*RATE/1000000d));
                        int last=(int)Math.min(dst.length,Math.ceil((info.presentationTimeUs-startMs*1000+frames*1000000d/rate)*RATE/1000000d));
                        for(int j=first;j<last;j++){int k=(int)((j*1000000d/RATE+startMs*1000-info.presentationTimeUs)*rate/1000000d);if(k<0||k>=frames)continue;double sum=0;for(int c=0;c<channels;c++){int off=info.offset+(k*channels+c)*bytes;sum+=bytes==4?b.getFloat(off)*32767:b.getShort(off);}dst[j]=(short)Math.max(-32768,Math.min(32767,Math.round(sum/channels)));written=true;}
                    }
                    done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;dec.releaseOutputBuffer(o,false);
                }
            }
            return written?dst:null;
        }finally{if(dec!=null){try{dec.stop();}catch(Exception ignored){}dec.release();}ex.release();}
    }
    static short[] process(short[] pcm,StudioProject p,int duration){
        if(pcm==null)return null;int len=Math.max(1,duration*48);short[] result=new short[len];
        // Resampling adjusts pitch together with speed. Audio can be independently offset.
        int peak=1;double sum=0;for(int i=0;i<len;i++){int src=(int)(i*p.speed);short s=src<pcm.length?pcm[src]:0;result[i]=s;peak=Math.max(peak,Math.abs((int)s));sum+=(double)s*s;}
        double rms=Math.sqrt(sum/len);double gain=p.normalize&&rms>0?Math.min(29200d/peak,5200d/rms):1;gain*=p.volume/100d;
        for(int i=0;i<len;i++)result[i]=(short)Math.max(-32768,Math.min(32767,Math.round(result[i]*gain)));
        return result;
    }
    static byte[] encode(short[] pcm,File temp)throws Exception{
        if(Build.VERSION.SDK_INT<29)throw new IOException("La exportación Opus requiere Android 10 o posterior. Puedes exportar sin audio.");
        MediaCodec enc=null;MediaMuxer mux=null;boolean muxStarted=false;boolean success=false;
        try{
            MediaFormat f=MediaFormat.createAudioFormat("audio/opus",RATE,1);f.setInteger(MediaFormat.KEY_BIT_RATE,32000);f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,8192);
            enc=MediaCodec.createEncoderByType("audio/opus");enc.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);enc.start();
            mux=new MediaMuxer(temp.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG);
            int index=0,track=-1;boolean input=false,done=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=android.os.SystemClock.elapsedRealtime()+45000;
            while(!done){
                if(Thread.interrupted()||android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Se agotó el tiempo al crear el sonido");
                if(!input){int i=enc.dequeueInputBuffer(10000);if(i>=0){ByteBuffer b=enc.getInputBuffer(i);b.clear();b.order(ByteOrder.nativeOrder());int n=Math.min(Math.min(b.remaining()/2,960),pcm.length-index);long pts=index*1000000L/RATE;for(int j=0;j<n;j++)b.putShort(pcm[index+j]);index+=n;input=n==0;enc.queueInputBuffer(i,0,n*2,pts,input?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);}}
                int o=enc.dequeueOutputBuffer(info,10000);
                if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(enc.getOutputFormat());mux.start();muxStarted=true;}
                else if(o>=0){if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){if(!muxStarted)throw new IOException("No se inicializó Opus");ByteBuffer b=enc.getOutputBuffer(o);b.position(info.offset);b.limit(info.offset+info.size);mux.writeSampleData(track,b,info);}done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;enc.releaseOutputBuffer(o,false);}
            }
            mux.stop();muxStarted=false;success=true;
        }finally{if(enc!=null){try{enc.stop();}catch(Exception ignored){}enc.release();}if(mux!=null){if(muxStarted)try{mux.stop();}catch(Exception ignored){}mux.release();}if(!success)temp.delete();}
        try(InputStream in=new FileInputStream(temp)){byte[] data=CatalogStore.read(in,256000);MediaChecks.check("sound.opus",data);return data;}finally{temp.delete();}
    }
}
