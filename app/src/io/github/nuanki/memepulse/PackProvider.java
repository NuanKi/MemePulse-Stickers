package io.github.nuanki.memepulse;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public final class PackProvider extends ContentProvider {
    static final String AUTHORITY="io.github.nuanki.memepulse.stickercontentprovider";
    private static final String[] META={"sticker_pack_identifier","sticker_pack_name","sticker_pack_publisher","sticker_pack_icon","android_play_store_link","ios_app_download_link","sticker_pack_publisher_email","sticker_pack_publisher_website","sticker_pack_privacy_policy_website","sticker_pack_license_agreement_website","image_data_version","whatsapp_will_not_cache_stickers","animated_sticker_pack"};
    private static final String[] STICKERS={"sticker_file_name","sticker_emoji","sticker_accessibility_text","sticker_sound_file_name"};
    static final class Sticker {
        final String image,sound,emoji,accessibility;
        final boolean temporary;
        Sticker(JSONObject o){temporary=o.optBoolean("temporary",false);image=o.optString("image_file");sound=o.optString("sound_file","");accessibility=o.optString("accessibility_text","");JSONArray a=o.optJSONArray("emojis");StringBuilder b=new StringBuilder();if(a!=null)for(int i=0;i<a.length();i++){if(i>0)b.append(',');b.append(a.optString(i));}emoji=b.toString();}
    }
    static final class Pack {
        final String id,name,publisher,tray,version;
        final List<Sticker> stickers=new ArrayList<>();
        Pack(JSONObject o){id=o.optString("identifier");name=o.optString("name");publisher=o.optString("publisher");tray=o.optString("tray_image_file");version=o.optString("image_data_version","1");JSONArray list=o.optJSONArray("stickers");if(list!=null)for(int j=0;j<list.length();j++)stickers.add(new Sticker(list.optJSONObject(j)));}
        boolean ready(){return PackState.importableCount(stickers.size());}
        boolean allows(String asset){if(tray.equals(asset))return true;for(Sticker s:stickers)if(s.image.equals(asset)||(!s.sound.isEmpty()&&s.sound.equals(asset)))return true;return false;}
        int sounds(){int n=0;for(Sticker s:stickers)if(!s.sound.isEmpty())n++;return n;}
    }
    static List<Pack> load(AssetManager assets){
        try(InputStream is=assets.open("contents.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=is.read(buf))!=-1)out.write(buf,0,n);
            return parse(new JSONObject(out.toString("UTF-8")));
        }catch(Exception e){throw new IllegalStateException("No se pudieron cargar los paquetes",e);}
    }
    static List<Pack> parse(JSONObject root)throws org.json.JSONException{
        JSONArray a=root.getJSONArray("sticker_packs");List<Pack> packs=new ArrayList<>();
        for(int i=0;i<a.length();i++)packs.add(new Pack(a.getJSONObject(i)));return packs;
    }
    private CatalogStore store; private StudioStore studio;
    @Override public boolean onCreate(){store=CatalogStore.get(getContext());studio=StudioStore.get(getContext());return true;}
    private Pack find(CatalogStore.Snapshot snapshot,String id){for(Pack p:snapshot.packs)if(p.id.equals(id))return p;return studio.find(id);}
    private boolean assetPath(CatalogStore.Snapshot snapshot,List<String> p){if(p.size()!=3||!p.get(0).equals("stickers_asset"))return false;Pack pk=find(snapshot,p.get(1));return pk!=null&&pk.ready()&&pk.allows(p.get(2));}
    @Override public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){
        List<String> p=u.getPathSegments(); MatrixCursor c;CatalogStore.Snapshot snap=store.snapshot();
        if(p.size()>=1 && p.get(0).equals("metadata") && p.size()<=2){
            c=new MatrixCursor(META);
            List<Pack> all=new ArrayList<>(snap.packs);all.addAll(studio.packs());for(Pack pk:all)if(pk.ready()&&(p.size()==1||pk.id.equals(p.get(1))))c.addRow(new Object[]{pk.id,pk.name,pk.publisher,pk.tray,"","","",GitHubCatalog.LINK,GitHubCatalog.PRIVACY,"",pk.version,0,1});
        }else if(p.size()==2 && p.get(0).equals("stickers")){
            c=new MatrixCursor(STICKERS);Pack pk=find(snap,p.get(1));if(pk!=null&&pk.ready())for(Sticker s:pk.stickers)c.addRow(new Object[]{s.image,s.emoji,s.accessibility.isEmpty()?null:s.accessibility,s.sound.isEmpty()?null:s.sound});
        }else throw new IllegalArgumentException("URI no válida");
        c.setNotificationUri(getContext().getContentResolver(),u);return c;
    }
    @Override public String getType(Uri u){
        List<String> p=u.getPathSegments();
        if(assetPath(store.snapshot(),p)){String f=p.get(2);return f.endsWith(".opus")?"audio/ogg":f.endsWith(".png")?"image/png":"image/webp";}
        if(p.size()>=1 && p.get(0).equals("metadata"))return "vnd.android.cursor."+(p.size()==1?"dir":"item")+"/vnd."+AUTHORITY+".metadata";
        if(p.size()==2 && p.get(0).equals("stickers"))return "vnd.android.cursor.dir/vnd."+AUTHORITY+".stickers";
        throw new IllegalArgumentException("URI no válida");
    }
    @Override public AssetFileDescriptor openAssetFile(Uri u,String mode)throws FileNotFoundException{
        List<String> p=u.getPathSegments();CatalogStore.Snapshot snap=store.snapshot();if(!assetPath(snap,p)||!"r".equals(mode))throw new FileNotFoundException("Archivo no disponible");
        try{return p.get(1).startsWith("local-")?studio.fd(p.get(1),p.get(2)):snap.fd(p.get(1)+"/"+p.get(2));}catch(IOException e){throw new FileNotFoundException("Archivo no disponible");}
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException("Solo lectura");}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException("Solo lectura");}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException("Solo lectura");}
}
