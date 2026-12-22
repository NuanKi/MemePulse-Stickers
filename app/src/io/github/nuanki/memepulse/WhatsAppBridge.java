package io.github.nuanki.memepulse;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static io.github.nuanki.memepulse.PackState.Status;

final class WhatsAppBridge {
    static final String NORMAL="com.whatsapp";
    static final String BUSINESS="com.whatsapp.w4b";
    private WhatsAppBridge(){}
    static String label(String pkg){return BUSINESS.equals(pkg)?"WhatsApp Business":"WhatsApp";}
    static boolean installed(Context c,String pkg){
        try { c.getPackageManager().getPackageInfo(pkg,0); return true; }
        catch(PackageManager.NameNotFoundException e){return false;}
        catch(RuntimeException e){return false;}
    }
    static Status query(Context c,String pkg,String id,boolean present){
        if(!present)return Status.ABSENT;
        Uri uri=new Uri.Builder().scheme("content").authority(pkg+".provider.sticker_whitelist_check")
                .appendPath("is_whitelisted").appendQueryParameter("authority",PackProvider.AUTHORITY)
                .appendQueryParameter("identifier",id).build();
        try(Cursor cursor=c.getContentResolver().query(uri,null,null,null,null)){
            if(cursor==null || !cursor.moveToFirst())return Status.UNKNOWN;
            int index=cursor.getColumnIndex("result");
            if(index<0 || cursor.isNull(index))return Status.UNKNOWN;
            int value=cursor.getInt(index);
            return value==1?Status.ADDED:value==0?Status.NOT_ADDED:Status.UNKNOWN;
        }catch(RuntimeException e){return Status.UNKNOWN;}
    }
    static Map<String,PackState> all(Context c,List<PackProvider.Pack> packs){
        boolean normal=installed(c,NORMAL),business=installed(c,BUSINESS);
        Map<String,PackState> map=new HashMap<>();
        for(PackProvider.Pack p:packs)if(p.ready())map.put(p.id,new PackState(query(c,NORMAL,p.id,normal),query(c,BUSINESS,p.id,business)));
        return map;
    }
    // The original integration: WhatsApp owns the native dialog and selects the
    // available operations according to its version and the current pack state.
    static Intent packDialog(PackProvider.Pack p,String pkg){
        if(!p.ready())throw new IllegalArgumentException("Paquete no importable");
        return new Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").setPackage(pkg)
             .putExtra("sticker_pack_id",p.id).putExtra("sticker_pack_authority",PackProvider.AUTHORITY)
             .putExtra("sticker_pack_name",p.name);
    }
}
