package io.github.nuanki.memepulse;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/** One time coordinate system for the ruler, media, audio and trim controls. */
final class StudioTimelineView extends View {
    interface Listener {
        void beginTrim();
        void trim(long start,long end,boolean finished);
        void scrub(long time,boolean finished);
        void viewportChanged();
    }
    private final Paint p=new Paint(3);
    private final float d;
    private final int surface,ink,muted,accent,accentForeground;
    private final Listener listener;
    private final ScaleGestureDetector scale;
    private long length=1,start,end,cursor,previewFrom=-1,offset,span=1,downStart,downEnd,downOffset;
    private float speed=1,downX; private int mode; private boolean pinched;
    private TreeMap<Long,Bitmap> frames=new TreeMap<>();
    private float[] peaks=new float[0];private long waveStart,waveEnd,freezeEnd=-1,marked=-1;private final TreeSet<Long> deleted=new TreeSet<>(),replaced=new TreeSet<>();private boolean mutedAudio;
    private static final int SCRUB=1,LEFT=2,RIGHT=3,PAN=4,OVERVIEW=5,MOVE=6;
    StudioTimelineView(Context c,int surface,int ink,int muted,int accent,int accentForeground,Listener l){
        super(c);d=getResources().getDisplayMetrics().density;this.surface=surface;this.ink=ink;this.muted=muted;this.accent=accent;this.accentForeground=accentForeground;listener=l;
        setContentDescription(getContext().getString(R.string.ui_linea_de_tiempo_arrastra_los_extremos_del_clip_desplaza_la_regla_y_pelliz));
        scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector g){pinched=true;return true;}
            @Override public boolean onScale(ScaleGestureDetector g){
                float f=Math.max(0,Math.min(1,(g.getFocusX()-pad())/width()));
                long anchor=offset+Math.round(span*f);long next=StudioTimelineMath.span(length,Math.round(span/g.getScaleFactor()));
                setWindow(anchor-Math.round(next*f),next);return true;
            }
        });
    }
    float pad(){return 12*d;}float width(){return Math.max(1,getWidth()-2*pad());}
    float x(long t){return pad()+(t-offset)*width()/span;}
    long time(float x){return StudioTimelineMath.clamp(offset+Math.round((x-pad())*span/width()),0,length);}
    long totalTime(float x){return StudioTimelineMath.clamp(Math.round((x-pad())*length/width()),0,length);}
    long from(){return offset;}long to(){return offset+span;}
    void configure(long len,long s,long e,long pos,float sp){length=Math.max(1,len);start=s;end=e;cursor=pos;speed=sp;span=StudioTimelineMath.span(length,Math.max(12000,e-s+2000));offset=StudioTimelineMath.offset(length,span,s-(span-(e-s))/2);invalidate();}
    void update(long s,long e,long pos,float sp){start=s;end=e;cursor=pos;speed=sp;invalidate();}
    void previewStart(long t){previewFrom=t;invalidate();}
    void reveal(long t){if(t<offset||t>offset+span)setWindow(t-span/2,span);}
    void follow(long t){if(t<offset||t>offset+span*.94)setWindow(t-span/5,span);}
    void setWindow(long o,long s){long n=StudioTimelineMath.span(length,s),v=StudioTimelineMath.offset(length,n,o);if(v==offset&&n==span)return;offset=v;span=n;invalidate();listener.viewportChanged();}
    void zoom(float factor){setWindow(cursor-Math.round(span*factor)/2,Math.round(span*factor));}
    void thumbnails(TreeMap<Long,Bitmap> b){for(Bitmap old:frames.values())if(!b.containsValue(old))old.recycle();frames=b;invalidate();}
    void effects(long freeze,Collection<Long> removed,Collection<Long> replacements,long marker,boolean mute){freezeEnd=freeze;deleted.clear();deleted.addAll(removed);replaced.clear();replaced.addAll(replacements);marked=marker;mutedAudio=mute;invalidate();}
    void clear(){thumbnails(new TreeMap<>());peaks=new float[0];}
    void waveform(float[] p,long a,long b){peaks=p;waveStart=a;waveEnd=b;invalidate();}
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float stroke){p.setColor(color);p.setStrokeWidth(stroke*d);c.drawLine(x,y,xx,yy,p);}
    private void text(Canvas c,String s,float x,float y,int color,float size){p.setColor(color);p.setTextSize(size*d);p.setTypeface(Typeface.create("sans-serif",0));c.drawText(s,x,y,p);}
    private void rect(Canvas c,float l,float t,float r,float b,int color,float radius){if(r<=l)return;p.setColor(color);c.drawRoundRect(l,t,r,b,radius*d,radius*d,p);}
    private String clock(long ms){return String.format(Locale.US,"%d:%02d",ms/60000,ms/1000%60);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float l=pad(),r=getWidth()-pad(),y=27*d,b=89*d,a=97*d,ab=120*d,oy=137*d,ob=147*d;
        c.save();c.clipRect(l,0,r,getHeight());
        long tick=StudioTimelineMath.tick(span,width()/d);
        for(long t=(offset/tick)*tick;t<=offset+span;t+=tick){float x=x(t);line(c,x,18*d,x,24*d,muted,.7f);text(c,tick<1000?String.format(Locale.US,"%.1f",t/1000f):clock(t),x+3*d,13*d,muted,10);}
        rect(c,l,y,r,b,surface,5);
        int cols=Math.max(1,(int)(width()/(54*d))+1);
        for(int i=0;i<cols;i++){float x=l+i*width()/cols,xx=l+(i+1)*width()/cols;Map.Entry<Long,Bitmap> lo=frames.floorEntry(time((x+xx)/2)),hi=frames.ceilingEntry(time((x+xx)/2));Map.Entry<Long,Bitmap> f=lo==null?hi:hi==null?lo:time((x+xx)/2)-lo.getKey()<hi.getKey()-time((x+xx)/2)?lo:hi;
            if(f!=null&&!f.getValue().isRecycled()){Bitmap bm=f.getValue();float ar=(xx-x)/(b-y);int sw=bm.getWidth(),sh=bm.getHeight(),cw=Math.min(sw,Math.round(sh*ar)),ch=Math.min(sh,Math.round(sw/ar));p.setColor(Color.WHITE);c.drawBitmap(bm,new Rect((sw-cw)/2,(sh-ch)/2,(sw+cw)/2,(sh+ch)/2),new RectF(x,y,xx,b),p);}line(c,xx,y,xx,b,0x66000000,.6f);}
        float xs=x(start),xe=x(end);
        if(freezeEnd>start)rect(c,Math.max(l,xs),y+4*d,Math.min(r,x(Math.min(end,freezeEnd))),y+9*d,0xffe4a25e,2);
        for(long t:replaced)if(t>=offset&&t<=offset+span)rect(c,x(t)-2*d,y+6*d,x(t)+2*d,y+19*d,accent,1);
        for(long t:deleted)if(t>=offset&&t<=offset+span)line(c,x(t),y+4*d,x(t),b-4*d,0xffea7474,2);
        if(marked>=offset&&marked<=offset+span)line(c,x(marked),y,x(marked),b,0xffe4a25e,2);rect(c,l,y,Math.min(r,xs),b,0x99000000,0);rect(c,Math.max(l,xe),y,r,b,0x99000000,0);
        int selection=StudioMath.duration(start,end,speed)>10000?0xffe4a25e:accent;
        float sl=Math.max(l,xs),sr=Math.min(r,xe);
        if(sr>sl){rect(c,sl,y,sr,y+3*d,selection,0);rect(c,sl,b-3*d,sr,b,selection,0);
            if(sr-sl>42*d){float center=(sl+sr)/2;rect(c,center-14*d,b-8*d,center+14*d,b,selection,3);}}
        if(xs>=l-1&&xs<=r)handle(c,xs,y,b,selection,true);if(xe>=l&&xe<=r+1)handle(c,xe,y,b,selection,false);
        rect(c,l,a,r,ab,surface,4);line(c,l,(a+ab)/2,r,(a+ab)/2,0x447f7f7f,.7f);
        if(peaks.length>0&&waveEnd>waveStart){float low=Math.max(l,x(waveStart)),high=Math.min(r,x(waveEnd));for(float xx=low;xx<high;xx+=2.5*d){int idx=(int)((time(xx)-waveStart)*peaks.length/(waveEnd-waveStart));if(idx>=0&&idx<peaks.length){float h=Math.max(d,peaks[idx]*(ab-a)*.45f);line(c,xx,(a+ab)/2-h,xx,(a+ab)/2+h,mutedAudio?muted:accentForeground,1.2f);}}}
        else text(c,getContext().getString(R.string.ui_audio),l+5*d,a+14*d,muted,10);
        float px=x(previewFrom);if(previewFrom>=start&&previewFrom<end&&px>=l&&px<=r){p.setColor(accentForeground);p.setStyle(Paint.Style.FILL);Path marker=new Path();marker.moveTo(px-5*d,a-4*d);marker.lineTo(px+5*d,a-4*d);marker.lineTo(px,a+4*d);marker.close();c.drawPath(marker,p);line(c,px,a+4*d,px,ab,accentForeground,1.4f);}
        float cx=x(cursor);if(cx>=l&&cx<=r){line(c,cx,18*d,cx,125*d,Color.WHITE,1.5f);rect(c,cx-5*d,18*d,cx+5*d,25*d,Color.WHITE,2);}
        c.restore();
        rect(c,l,oy,r,ob,surface,5);rect(c,l+start*width()/length,oy+3*d,l+end*width()/length,ob-3*d,accent,2);
        float ol=l+offset*width()/length,orr=l+(offset+span)*width()/length;p.setColor(muted);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);c.drawRoundRect(ol,oy-2*d,orr,ob+2*d,4*d,4*d,p);p.setStyle(Paint.Style.FILL);
        line(c,l+cursor*width()/length,oy-2*d,l+cursor*width()/length,ob+2*d,ink,1.1f);
    }
    void handle(Canvas c,float x,float y,float b,int color,boolean left){rect(c,x-7*d,y,x+7*d,b,color,3);line(c,x-1*d,(y+b)/2-8*d,x-1*d,(y+b)/2+8*d,0xff25303b,1.5f);line(c,x+2*d,(y+b)/2-8*d,x+2*d,(y+b)/2+8*d,0xff25303b,1.5f);}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        scale.onTouchEvent(e);int action=e.getActionMasked();float x=e.getX(),y=e.getY();
        if(action==MotionEvent.ACTION_DOWN){getParent().requestDisallowInterceptTouchEvent(true);pinched=false;downX=x;downStart=start;downEnd=end;downOffset=offset;
            if(y>=128*d){mode=OVERVIEW;overview(x);}
            else if(y<24*d){if(Math.abs(x-x(cursor))<13*d){mode=SCRUB;listener.scrub(Math.min(length-1,time(x)),false);}else mode=PAN;}
            else if(y<=93*d&&Math.min(Math.abs(x-x(start)),Math.abs(x-x(end)))<20*d){mode=Math.abs(x-x(start))<=Math.abs(x-x(end))?LEFT:RIGHT;listener.beginTrim();}
            else if(y>=80*d&&y<=93*d&&Math.abs(x-(Math.max(pad(),x(start))+Math.min(getWidth()-pad(),x(end)))/2)<19*d&&x>x(start)&&x<x(end)){mode=MOVE;listener.beginTrim();}
            else{mode=SCRUB;listener.scrub(Math.min(length-1,time(x)),false);}return true;}
        if(e.getPointerCount()>1){pinched=true;return true;}
        if(action==MotionEvent.ACTION_MOVE&&!pinched){switch(mode){
            case LEFT:case RIGHT:case MOVE:
                if(x<pad()+3*d&&offset>0)setWindow(offset-Math.max(20,span/35),span);
                if(x>getWidth()-pad()-3*d&&offset+span<length)setWindow(offset+Math.max(20,span/35),span);
                long t=time(x);if(mode==LEFT)listener.trim(StudioTimelineMath.clamp(t,0,end-100),end,false);
                else if(mode==RIGHT)listener.trim(start,StudioTimelineMath.clamp(t,start+100,length),false);
                else{long ns=StudioTimelineMath.clamp(downStart+Math.round((x-downX)*span/width())+offset-downOffset,0,length-(downEnd-downStart));listener.trim(ns,ns+downEnd-downStart,false);}break;
            case PAN:setWindow(downOffset-Math.round((x-downX)*span/width()),span);break;
            case OVERVIEW:overview(x);break;
            case SCRUB:listener.scrub(Math.min(length-1,time(x)),false);break;
        }return true;}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){if(mode==LEFT||mode==RIGHT||mode==MOVE)listener.trim(start,end,true);else if(!pinched&&action==MotionEvent.ACTION_UP){if(mode==SCRUB)listener.scrub(Math.min(length-1,time(x)),true);else if(mode==OVERVIEW)listener.scrub(Math.min(length-1,totalTime(x)),true);else if(mode==PAN&&Math.abs(x-downX)<5*d)listener.scrub(Math.min(length-1,time(x)),true);}mode=0;performClick();return true;}return true;
    }
    private void overview(float x){long t=totalTime(x);setWindow(t-span/2,span);listener.scrub(Math.min(length-1,t),false);}
    @Override public boolean performClick(){super.performClick();return true;}
}
