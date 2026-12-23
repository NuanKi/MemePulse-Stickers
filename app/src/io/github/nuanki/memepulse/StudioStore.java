package io.github.nuanki.memepulse;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.*;

/** Local-only projects and sticker packs, independent of the downloadable catalogue. */
final class StudioStore {
    private static StudioStore instance;
    static synchronized StudioStore get(Context c){if(instance==null)instance=new StudioStore(c.getApplicationContext());return instance;}
    final Context context;final File sources,projects,packs;
    private StudioStore(Context c){context=c;File root=new File(c.getFilesDir(),"studio-v1");sources=new File(root,"sources");projects=new File(root,"projects");packs=new File(root,"packs");sources.mkdirs();projects.mkdirs();packs.mkdirs();}
    static String token(){return UUID.randomUUID().toString();}
    static boolean safe(String name){return name!=null&&name.matches("[a-zA-Z0-9_-]+(?:\\.[a-zA-Z0-9]+)?");}
    File source(String name)throws IOException{if(!safe(name))throw new IOException("Archivo no válido");File f=new File(sources,name);if(!f.isFile())throw new IOException("No se encuentra el original");return f;}
    String importFile(Uri uri)throws IOException{
        String name=token()+".media";File f=new File(sources,name);
        try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){
            if(in==null)throw new IOException("No se pudo leer el archivo");byte[] buf=new byte[65536];long total=0;int n;
            while((n=in.read(buf))!=-1){if(Thread.interrupted())throw new IOException("Cancelado");total+=n;if(total>250L*1024*1024)throw new IOException("El máximo por archivo es 250 MB");out.write(buf,0,n);}
            if(total==0)throw new IOException("Archivo vacío");
        }catch(Exception e){f.delete();throw new IOException(e.getMessage(),e);}return name;
    }
    static void write(File f,byte[] data)throws IOException{AtomicFile a=new AtomicFile(f);FileOutputStream out=a.startWrite();try{out.write(data);a.finishWrite(out);}catch(IOException e){a.failWrite(out);throw e;}}
    static JSONObject read(File f)throws Exception{try(InputStream in=new AtomicFile(f).openRead()){return new JSONObject(new String(CatalogStore.read(in,1024*1024),java.nio.charset.StandardCharsets.UTF_8));}}
    synchronized void save(StudioProject p)throws IOException{if(!safe(p.id))throw new IOException("Proyecto no válido");write(new File(projects,p.id+".json"),p.json().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    synchronized List<StudioProject> projects(){List<StudioProject> list=new ArrayList<>();File[] all=projects.listFiles((dir,name)->name.endsWith(".json"));if(all!=null)for(File f:all)try{list.add(StudioProject.parse(read(f)));}catch(Exception ignored){}list.sort((a,b)->a.name.compareToIgnoreCase(b.name));return list;}
    synchronized void deleteProject(StudioProject p){if(safe(p.id))new AtomicFile(new File(projects,p.id+".json")).delete();}
    synchronized List<PackProvider.Pack> packs(){List<PackProvider.Pack> list=new ArrayList<>();File[] all=packs.listFiles(File::isDirectory);if(all!=null)for(File f:all)try{JSONObject o=read(new File(f,"pack.json"));if(o.optString("identifier").equals(f.getName()))list.add(new PackProvider.Pack(o));}catch(Exception ignored){}list.sort((a,b)->a.name.compareToIgnoreCase(b.name));return list;}
    private File dir(String id)throws IOException{if(!safe(id)||!id.startsWith("local-"))throw new IOException("Paquete no válido");return new File(packs,id);}
    private JSONObject pack(String id)throws Exception{return read(new File(dir(id),"pack.json"));}
    private void savePack(String id,JSONObject j)throws Exception{j.put("image_data_version",token());write(new File(dir(id),"pack.json"),j.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));try{context.getContentResolver().notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/metadata"),null);context.getContentResolver().notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/metadata/"+id),null);context.getContentResolver().notifyChange(Uri.parse("content://"+PackProvider.AUTHORITY+"/stickers/"+id),null);}catch(RuntimeException ignored){}}
    synchronized String create(String name)throws Exception{
        String id="local-"+token();File d=dir(id);if(!d.mkdirs())throw new IOException("No se pudo crear paquete");
        JSONObject j=new JSONObject().put("identifier",id).put("name",name.trim()).put("publisher","MemePulse Studio").put("tray_image_file","tray.png").put("animated_sticker_pack",true).put("stickers",new JSONArray());
        Bitmap icon=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(icon);Paint p=new Paint(3);p.setColor(0xff7860c5);c.drawRoundRect(4,4,92,92,24,24,p);p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);c.drawRoundRect(28,24,68,72,10,10,p);p.setStyle(Paint.Style.FILL);c.drawCircle(48,48,6,p);ByteArrayOutputStream png=new ByteArrayOutputStream();icon.compress(Bitmap.CompressFormat.PNG,100,png);icon.recycle();write(new File(d,"tray.png"),png.toByteArray());savePack(id,j);return id;
    }
    synchronized void add(String id,byte[] image,byte[] sound,String emoji,String label)throws Exception{
        MediaChecks.check("sticker.webp",image);if(sound!=null)MediaChecks.check("sound.opus",sound);
        JSONObject j=pack(id);JSONArray a=j.getJSONArray("stickers");if(a.length()>=30)throw new IOException("El paquete ya tiene 30 stickers");
        String n=token();File d=dir(id);write(new File(d,n+".webp"),image);JSONObject s=new JSONObject().put("image_file",n+".webp").put("emojis",new JSONArray().put(emoji.isEmpty()?"🙂":emoji)).put("accessibility_text",label.length()>255?label.substring(0,255):label);
        if(sound!=null){write(new File(d,n+".opus"),sound);s.put("sound_file",n+".opus");}
        a.put(s);savePack(id,j);
    }
    synchronized void remove(String id,String image)throws Exception{
        JSONObject j=pack(id);JSONArray old=j.getJSONArray("stickers");JSONArray next=new JSONArray();for(int i=0;i<old.length();i++){JSONObject s=old.getJSONObject(i);if(!image.equals(s.optString("image_file")))next.put(s);}
        j.put("stickers",next);savePack(id,j); // retain old files for WhatsApp readers; never offer unlisted files
    }
    synchronized void rename(String id,String name)throws Exception{JSONObject j=pack(id);j.put("name",name.trim());savePack(id,j);}
    synchronized PackProvider.Pack find(String id){try{return new PackProvider.Pack(pack(id));}catch(Exception e){return null;}}
    synchronized File asset(String id,String name)throws IOException{PackProvider.Pack p=find(id);if(p==null||!safe(name)||!p.allows(name))throw new FileNotFoundException("Archivo no disponible");File f=new File(dir(id),name);if(!f.isFile())throw new FileNotFoundException("Archivo no disponible");return f;}
    AssetFileDescriptor fd(String id,String name)throws IOException{File f=asset(id,name);return new AssetFileDescriptor(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY),0,f.length());}
}
