package io.github.nuanki.memepulse;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

/** Bounded, shared thumbnail cache, with coalesced off-main-thread decoding.
    View references are weak and only current, attached targets are updated. */
final class ThumbnailLoader {
    private final CatalogStore.Snapshot assets;
    private final Handler main;
    private final BooleanSupplier reduce;
    private final ExecutorService worker=Executors.newFixedThreadPool(2);
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(10*1024*1024){
        @Override protected int sizeOf(String key,Bitmap b){return b.getAllocationByteCount();}
    };
    private final Map<String,List<WeakReference<ImageView>>> waiting=new HashMap<>();
    private boolean closed;
    ThumbnailLoader(CatalogStore.Snapshot a,Handler handler,BooleanSupplier reduced){assets=a;main=handler;reduce=reduced;}
    Bitmap cached(String path){return cache.get(path);}
    void load(ImageView view,String path){
        if(closed)return;
        view.setTag(path);view.setAlpha(1f);
        Bitmap cached=cache.get(path);
        if(cached!=null){view.setImageBitmap(cached);return;}
        List<WeakReference<ImageView>> list=waiting.get(path);
        if(list!=null){list.add(new WeakReference<>(view));return;}
        list=new ArrayList<>();list.add(new WeakReference<>(view));waiting.put(path,list);
        worker.execute(()->{
            Bitmap result=null;
            try(InputStream in=assets.open(path)){BitmapFactory.Options o=new BitmapFactory.Options();
                o.inSampleSize=path.endsWith(".webp")?2:1;result=BitmapFactory.decodeStream(in,null,o);
            }catch(Exception ignored){}
            final Bitmap decoded=result;
            main.post(()->{
                if(closed)return;
                List<WeakReference<ImageView>> targets=waiting.remove(path);
                if(decoded==null||targets==null)return;
                cache.put(path,decoded);
                for(WeakReference<ImageView> ref:targets){ImageView v=ref.get();
                    if(v!=null&&path.equals(v.getTag())){
                        v.setImageBitmap(decoded);if(v.isAttachedToWindow())Motion.reveal(v,reduce.getAsBoolean());
                    }
                }
            });
        });
    }
    void close(){closed=true;worker.shutdownNow();waiting.clear();cache.evictAll();}
}
