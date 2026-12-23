package io.github.nuanki.memepulse;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** Public GitHub catalogue: pin every raw file to a single commit; verify Git blob IDs and limits. */
final class GitHubCatalog {
    static final String REPO="NuanKi/MemePulse-Stickers";
    static final String LINK="https://github.com/"+REPO;
    static final String GUIDE=LINK+"/blob/main/docs/guide/packs.md";
    static final String PRIVACY=LINK+"/blob/main/PRIVACY.md";
    private static final String API="https://api.github.com/repos/"+REPO;
    private static final String RAW="https://raw.githubusercontent.com/"+REPO+"/";
    private static final int META_MAX=16*1024, TREE_MAX=2*1024*1024;
    private static final long MAX_TOTAL=100L*1024*1024;
    static final class Blob {
        final String path,sha;final int size;
        Blob(String p,String s,int n)throws IOException{path=p;sha=s;size=n;if(!CatalogRules.sha(s)||n<=0)throw new IOException("Invalid blob");}
    }
    static final class Folder {
        final String slug;final TreeMap<String,Blob> files=new TreeMap<>();
        JSONObject config;int order;
        Folder(String s){slug=s;}
    }
    static JSONObject fetch(CatalogStore store,String installed)throws Exception{
        JSONObject head=json(API+"/commits/main",TREE_MAX);
        String rev=head.getString("sha");
        if(!CatalogRules.sha(rev))throw new IOException("Invalid revision");
        if(rev.equals(installed))return null;
        String tree=head.getJSONObject("commit").getJSONObject("tree").getString("sha");
        if(!CatalogRules.sha(tree))throw new IOException("Invalid tree");
        JSONObject listing=json(API+"/git/trees/"+tree+"?recursive=1",TREE_MAX);
        if(listing.optBoolean("truncated",false))throw new IOException("Incomplete tree");
        JSONArray list=listing.getJSONArray("tree");TreeMap<String,Folder> folders=new TreeMap<>();
        for(int i=0;i<list.length();i++){
            JSONObject o=list.getJSONObject(i);if(!"blob".equals(o.optString("type"))||!"100644".equals(o.optString("mode")))continue;
            String p=o.getString("path");String[] split=p.split("/",-1);
            if(split.length!=3||!"packs".equals(split[0])||!CatalogRules.safeId(split[1]))continue;
            String name=split[2];
            if(!name.matches("[a-zA-Z0-9_-]{1,80}\\.(webp|opus|png|json)"))continue;
            Folder f=folders.computeIfAbsent(split[1],Folder::new);f.files.put(name,new Blob(p,o.getString("sha"),o.getInt("size")));
        }
        List<Folder> ordered=new ArrayList<>();
        for(Folder f:folders.values()){
            Blob config=f.files.get("pack.json");if(config==null)continue;
            byte[] content=bytes(RAW+rev+"/"+config.path,META_MAX);verify(config,content,META_MAX);
            f.config=new JSONObject(new String(content,StandardCharsets.UTF_8));
            if(f.config.optInt("schema")!=1)throw new IOException("Unsupported pack schema");
            f.order=f.config.optInt("order",1000);ordered.add(f);
        }
        if(ordered.isEmpty()||ordered.size()>100)throw new IOException("Invalid pack count");
        ordered.sort(Comparator.comparingInt((Folder f)->f.order).thenComparing(f->f.slug));
        JSONArray packs=new JSONArray();JSONObject mapping=new JSONObject();Set<String> ids=new HashSet<>();long total=0;
        for(Folder f:ordered){
            JSONObject cfg=f.config;String id=cfg.getString("identifier"),name=cfg.getString("name"),publisher=cfg.optString("publisher","MemePulse");
            if(!CatalogRules.safeId(id)||!ids.add(id)||name.isEmpty()||name.length()>128||publisher.isEmpty()||publisher.length()>128)throw new IOException("Invalid pack identity");
            String tray=cfg.optString("tray_image_file","tray.png");if(!tray.matches("[a-zA-Z0-9_-]{1,80}\\.png"))throw new IOException("Invalid tray");
            Blob icon=f.files.get(tray);if(icon==null)throw new IOException("Missing tray");
            List<String> all=new ArrayList<>(),temporaries=new ArrayList<>();
            for(String filename:f.files.keySet())if(filename.endsWith(".webp"))all.add(filename.substring(0,filename.length()-5));
            JSONArray temp=cfg.optJSONArray("temporary");
            if(temp!=null)for(int i=0;i<temp.length();i++){String v=temp.getString(i);if(!CatalogRules.safeStem(v))throw new IOException("Invalid temporary");temporaries.add(v);}
            List<String> active=CatalogRules.active(all,temporaries);
            if(active.isEmpty())continue;
            JSONObject emojiMap=cfg.optJSONObject("emojis");JSONArray stickers=new JSONArray();
            StringBuilder fingerprint=new StringBuilder();part(fingerprint,id);part(fingerprint,name);part(fingerprint,publisher);part(fingerprint,icon.sha);
            total+=icon.size;if(total>MAX_TOTAL)throw new IOException("Catalogue too large");
            acquire(store,rev,id,tray,icon,50000);mapping.put(id+"/"+tray,icon.sha);
            for(String stem:active){
                String image=stem+".webp",sound=stem+".opus";Blob img=f.files.get(image),aud=f.files.get(sound);
                total+=img.size+(aud==null?0:aud.size);if(total>MAX_TOTAL)throw new IOException("Catalogue too large");
                acquire(store,rev,id,image,img,500000);mapping.put(id+"/"+image,img.sha);
                JSONObject s=new JSONObject();s.put("image_file",image);
                if(aud!=null){acquire(store,rev,id,sound,aud,256000);mapping.put(id+"/"+sound,aud.sha);s.put("sound_file",sound);}
                JSONArray em=emojiMap==null?null:emojiMap.optJSONArray(stem);if(em==null)em=new JSONArray().put("😂");
                if(em.length()<1||em.length()>3)throw new IOException("Invalid emojis");
                StringBuilder es=new StringBuilder();
                for(int j=0;j<em.length();j++){String e=em.getString(j);if(e.isEmpty()||e.length()>32)throw new IOException("Invalid emoji");if(j>0)es.append(',');es.append(e);}
                s.put("emojis",em);if(temporaries.contains(stem))s.put("temporary",true);
                stickers.put(s);part(fingerprint,stem);part(fingerprint,img.sha);part(fingerprint,aud==null?"":aud.sha);part(fingerprint,es.toString());
            }
            String hash=hex(MessageDigest.getInstance("SHA-256").digest(fingerprint.toString().getBytes(StandardCharsets.UTF_8)));
            String version=hash.equals(cfg.optString("legacy_fingerprint"))?cfg.optString("legacy_version",hash):hash;
            JSONObject p=new JSONObject();p.put("identifier",id);p.put("name",name);p.put("publisher",publisher);p.put("tray_image_file",tray);p.put("image_data_version",version);
            p.put("animated_sticker_pack",true);p.put("stickers",stickers);packs.put(p);
        }
        if(packs.length()==0)throw new IOException("Empty catalogue");
        return new JSONObject().put("revision",rev).put("sticker_packs",packs).put("asset_blobs",mapping);
    }
    private static void part(StringBuilder b,String s){b.append(s).append('\n');}
    private static JSONObject json(String url,int max)throws Exception{return new JSONObject(new String(bytes(url,max),StandardCharsets.UTF_8));}
    private static byte[] bytes(String url,int max)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent","MemePulse/7.0");c.setRequestProperty("Cache-Control","no-cache");
        if(url.startsWith(API))c.setRequestProperty("Accept","application/vnd.github+json");
        try{
            if(c.getResponseCode()!=200)throw new IOException("GitHub HTTP "+c.getResponseCode());
            long n=c.getContentLengthLong();if(n>max)throw new IOException("Download too large");
            try(InputStream in=c.getInputStream()){return CatalogStore.read(in,max);}
        }finally{c.disconnect();}
    }
    private static void acquire(CatalogStore store,String rev,String id,String filename,Blob ref,int max)throws Exception{
        if(ref.size>max)throw new IOException("Sticker exceeds size limit");
        File dest=new File(store.blobs,ref.sha);byte[] d=null;
        if(dest.isFile()&&dest.length()==ref.size){
            try(InputStream in=new FileInputStream(dest)){d=CatalogStore.read(in,max);verify(ref,d,max);MediaChecks.check(filename,d);return;}
            catch(Exception ignored){d=null;}
        }
        // Seed the first remote snapshot from existing APK assets whenever identical.
        try(InputStream in=store.context.getAssets().open(id+"/"+filename)){
            d=CatalogStore.read(in,max);verify(ref,d,max);
        }catch(Exception ignored){d=null;}
        if(d==null){d=bytes(RAW+rev+"/"+ref.path,max);verify(ref,d,max);}
        MediaChecks.check(filename,d);
        File tmp=File.createTempFile("incoming-", ".tmp",store.blobs);
        try(FileOutputStream out=new FileOutputStream(tmp)){out.write(d);out.getFD().sync();}
        try{if(!tmp.renameTo(dest))throw new IOException("Could not store asset");}finally{if(tmp.exists())tmp.delete();}
    }
    private static void verify(Blob b,byte[] value,int max)throws Exception{
        if(value.length!=b.size||value.length>max)throw new IOException("Invalid blob size");
        MessageDigest sha=MessageDigest.getInstance("SHA-1");sha.update(("blob "+value.length+"\0").getBytes(StandardCharsets.UTF_8));
        if(!hex(sha.digest(value)).equals(b.sha))throw new IOException("Blob hash mismatch");
    }
    static String hex(byte[] data){StringBuilder b=new StringBuilder();for(byte v:data)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}
}
