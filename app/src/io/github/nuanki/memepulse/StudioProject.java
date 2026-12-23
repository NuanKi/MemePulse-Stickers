package io.github.nuanki.memepulse;
import org.json.*;
import java.util.*;

final class StudioProject {
    String id=UUID.randomUUID().toString(), name="Nuevo meme", source="", audio="", text="";
    long length,start,end,freezeEnd=-1,freezeFrame=-1,audioStart=0;
    int left,top,right,bottom,volume=100,fps=0,quality=-1,sourceFps=30;
    float speed=1,anchorX=.5f,anchorY=.5f;
    boolean fill=false,mute=false,normalize=true;
    final TreeMap<Long,Long> replace=new TreeMap<>();
    final TreeSet<Long> deleted=new TreeSet<>();
    JSONObject json(){
        try{
            JSONObject j=new JSONObject();
            j.put("id",id).put("name",name).put("source",source).put("audio",audio).put("text",text).put("length",length).put("start",start).put("end",end).put("freezeEnd",freezeEnd).put("freezeFrame",freezeFrame).put("audioStart",audioStart)
             .put("left",left).put("top",top).put("right",right).put("bottom",bottom).put("volume",volume).put("fps",fps).put("quality",quality).put("sourceFps",sourceFps).put("speed",speed).put("anchorX",anchorX).put("anchorY",anchorY).put("fill",fill).put("mute",mute).put("normalize",normalize);
            JSONObject r=new JSONObject();for(Map.Entry<Long,Long> e:replace.entrySet())r.put(String.valueOf(e.getKey()),e.getValue());
            JSONArray d=new JSONArray();for(long v:deleted)d.put(v);return j.put("replace",r).put("deleted",d);
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static StudioProject parse(JSONObject j){
        StudioProject p=new StudioProject();p.id=j.optString("id",p.id);p.name=j.optString("name",p.name);p.source=j.optString("source");p.audio=j.optString("audio");p.text=j.optString("text");
        p.length=j.optLong("length");p.start=j.optLong("start");p.end=j.optLong("end");p.freezeEnd=j.optLong("freezeEnd",-1);p.freezeFrame=j.optLong("freezeFrame",-1);p.audioStart=j.optLong("audioStart");
        p.left=j.optInt("left");p.top=j.optInt("top");p.right=j.optInt("right");p.bottom=j.optInt("bottom");p.volume=j.optInt("volume",100);p.fps=j.optInt("fps",0);if(!j.has("quality")&&p.fps==15)p.fps=0;p.fps=Math.max(0,Math.min(60,p.fps));p.quality=Math.max(-1,Math.min(100,j.optInt("quality",-1)));p.sourceFps=Math.max(1,Math.min(120,j.optInt("sourceFps",30)));p.speed=(float)j.optDouble("speed",1);p.anchorX=(float)j.optDouble("anchorX",.5);p.anchorY=(float)j.optDouble("anchorY",.5);
        p.fill=j.optBoolean("fill");p.mute=j.optBoolean("mute");p.normalize=j.optBoolean("normalize",true);
        JSONObject r=j.optJSONObject("replace");if(r!=null){Iterator<String> keys=r.keys();while(keys.hasNext()){String k=keys.next();p.replace.put(Long.parseLong(k),r.optLong(k));}}
        JSONArray d=j.optJSONArray("deleted");if(d!=null)for(int i=0;i<d.length();i++)p.deleted.add(d.optLong(i));
        return p;
    }
    StudioProject copy(){return parse(json());}
    String imageKey(){try{JSONObject j=json();for(String k:new String[]{"id","name","audio","audioStart","mute","volume","normalize","sourceFps"})j.remove(k);return j.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    long visualTime(long t){return visualTime(t,sourceFps);}
    long visualTime(long t,int rate){if(freezeEnd>=start&&t<freezeEnd&&freezeFrame>=0)return freezeFrame;Map.Entry<Long,Long> a=replace.floorEntry(t),b=replace.ceilingEntry(t);Map.Entry<Long,Long> e=a==null?b:b==null?a:t-a.getKey()<=b.getKey()-t?a:b;return e!=null&&Math.abs(t-e.getKey())<=Math.max(1,Math.round(500f*speed/Math.max(1,rate)))?e.getValue():t;}
    boolean dropped(long t){return dropped(t,sourceFps);}
    boolean dropped(long t,int rate){Long a=deleted.floor(t),b=deleted.ceiling(t);long half=Math.max(1,Math.round(500f*speed/Math.max(1,rate)));return (a!=null&&t-a<=half)||(b!=null&&b-t<=half);}
    int duration(){return StudioMath.duration(start,end,speed);}
}
