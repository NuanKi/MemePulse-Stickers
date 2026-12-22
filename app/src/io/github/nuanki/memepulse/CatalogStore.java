package io.github.nuanki.memepulse;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.os.ParcelFileDescriptor;
import android.util.AtomicFile;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;

/** Immutable snapshot pointer. Provider reads are disk-only; network never runs on its binder threads. */
final class CatalogStore {
    private static CatalogStore instance;
    static synchronized CatalogStore get(Context context){
        if(instance==null)instance=new CatalogStore(context.getApplicationContext());
        return instance;
    }
    final Context context;
    final File directory,blobs;
    private final AtomicFile index;
    private volatile Snapshot current;
    private long lastAttempt;
    private CatalogStore(Context context) {
        this.context=context;
        directory=new File(context.getFilesDir(),"catalog-v1");blobs=new File(directory,"blobs");blobs.mkdirs();
        index=new AtomicFile(new File(directory,"current.json"));
        current=load();
    }
    static final class Snapshot {
        final AssetManager assets; final File directory; final String revision;
        final List<PackProvider.Pack> packs;
        final Map<String,String> files;
        Snapshot(AssetManager a,File dir,String rev,List<PackProvider.Pack> p,Map<String,String> f){
            assets=a;directory=dir;revision=rev;packs=Collections.unmodifiableList(p);files=Collections.unmodifiableMap(f);
        }
        File disk(String path)throws FileNotFoundException{
            if(revision.isEmpty())return null;
            String hash=files.get(path);
            if(!CatalogRules.sha(hash))throw new FileNotFoundException("Asset unavailable");
            File f=new File(directory,hash);if(!f.isFile())throw new FileNotFoundException("Asset missing");
            return f;
        }
        InputStream open(String path)throws IOException{File f=disk(path);return f==null?assets.open(path):new FileInputStream(f);}
        AssetFileDescriptor fd(String path)throws IOException{File f=disk(path);return f==null?assets.openFd(path):new AssetFileDescriptor(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY),0,f.length());}
    }
    Snapshot snapshot(){return current;}
    private Snapshot load(){
        try(InputStream in=index.openRead()){
            JSONObject root=new JSONObject(new String(read(in,2*1024*1024),java.nio.charset.StandardCharsets.UTF_8));
            return fromJson(root);
        }catch(Exception ignored){return new Snapshot(context.getAssets(),blobs,"",PackProvider.load(context.getAssets()),new HashMap<>());}
    }
    private Snapshot fromJson(JSONObject root)throws Exception{
        String revision=root.getString("revision");if(!CatalogRules.sha(revision))throw new IOException("Invalid revision");
        List<PackProvider.Pack> packs=PackProvider.parse(root);
        if(packs.isEmpty())throw new IOException("Empty catalogue");
        Map<String,String> paths=new HashMap<>();JSONObject fileMap=root.getJSONObject("asset_blobs");
        Iterator<String> keys=fileMap.keys();
        while(keys.hasNext()){String path=keys.next(),hash=fileMap.getString(path);if(!CatalogRules.sha(hash)||!new File(blobs,hash).isFile())throw new IOException("Missing asset");paths.put(path,hash);}
        for(PackProvider.Pack p:packs){
            if(!paths.containsKey(p.id+"/"+p.tray))throw new IOException("Missing tray");
            for(PackProvider.Sticker s:p.stickers){if(!paths.containsKey(p.id+"/"+s.image)||(!s.sound.isEmpty()&&!paths.containsKey(p.id+"/"+s.sound)))throw new IOException("Missing sticker");}
        }
        return new Snapshot(context.getAssets(),blobs,revision,packs,paths);
    }
    static byte[] read(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("File too large");out.write(b,0,n);}
        return out.toByteArray();
    }
    static final class Result {
        final boolean changed,success,skipped; final String message;
        Result(boolean c,boolean s,boolean k,String m){changed=c;success=s;skipped=k;message=m;}
    }
    long lastSuccess(){return context.getSharedPreferences("catalog",Context.MODE_PRIVATE).getLong("last_success",0);}
    synchronized Result sync(boolean manual){
        long now=android.os.SystemClock.elapsedRealtime();
        if(lastAttempt>0&&now-lastAttempt<(manual?10000:300000))return new Result(false,true,true,"");
        lastAttempt=now;
        try{
            JSONObject root=GitHubCatalog.fetch(this,current.revision);
            if(root!=null){
                Snapshot next=fromJson(root);
                FileOutputStream out=null;
                try{out=index.startWrite();out.write(root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));index.finishWrite(out);}
                catch(Exception e){if(out!=null)index.failWrite(out);throw e;}
                current=next;
                try{
                    android.content.ContentResolver resolver=context.getContentResolver();
                    resolver.notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/metadata"),null);
                    for(PackProvider.Pack p:next.packs){
                        resolver.notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/metadata/"+p.id),null);
                        resolver.notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/stickers/"+p.id),null);
                    }
                }catch(RuntimeException ignored){}
                prune(next);
            }
            context.getSharedPreferences("catalog",Context.MODE_PRIVATE).edit().putLong("last_success",System.currentTimeMillis()).apply();
            return new Result(root!=null,true,false,root!=null?"Catálogo actualizado":"Catálogo al día");
        }catch(Exception e){return new Result(false,false,false,"Sin sincronizar · copia local disponible");}
    }
    private void prune(Snapshot snap){
        // Blobs are immutable; leave unused files for seven days so in-flight readers are safe.
        Set<String> keep=new HashSet<>(snap.files.values());File[] all=blobs.listFiles();
        if(all==null)return;
        long cutoff=System.currentTimeMillis()-7L*24*60*60*1000;
        for(File f:all)if(!keep.contains(f.getName())&&f.lastModified()<cutoff)f.delete();
    }
}
