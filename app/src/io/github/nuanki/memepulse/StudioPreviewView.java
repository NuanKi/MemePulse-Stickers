package io.github.nuanki.memepulse;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.FrameLayout;

/** Hardware playback surface with nondestructive framing and a direct crop overlay. */
final class StudioPreviewView extends FrameLayout {
    interface Listener {void begin();void changed(boolean end);}
    final TextureView texture;
    private final Overlay overlay;
    private final Paint p=new Paint(3);
    private final float d;
    private final int accent,background;
    private final Listener listener;
    private StudioProject project;
    private int sw=16,sh=9;
    private boolean crop,frameMode;
    private Bitmap frame;
    private RectF canvas=new RectF(),source=new RectF(),region=new RectF(),full=new RectF(),cropBox=new RectF();
    private float downX,downY,ax,ay;private int left,top,right,bottom,gesture;
    StudioPreviewView(Context c,int background,int accent,Listener l){
        super(c);this.accent=accent;this.background=background;listener=l;d=getResources().getDisplayMetrics().density;
        setBackgroundColor(background);
        texture=new TextureView(c);texture.setOpaque(false);addView(texture,new LayoutParams(-1,-1));
        overlay=new Overlay(c);addView(overlay,new LayoutParams(-1,-1));
        overlay.setContentDescription(getContext().getString(R.string.ui_lienzo_en_encuadre_arrastra_las_esquinas_o_los_bordes_para_recortar_en_re));
    }
    void update(StudioProject p,boolean cropMode){project=p;crop=cropMode;layoutContent();}
    void size(int w,int h){if(w>0&&h>0){sw=w;sh=h;layoutContent();}}
    void frame(Bitmap b){if(frame!=null&&frame!=b)frame.recycle();frame=b;frameMode=b!=null;if(b!=null){sw=b.getWidth();sh=b.getHeight();}layoutContent();}
    void clearFrame(){frameMode=false;overlay.invalidate();}
    void useFrame(boolean show){frameMode=show&&frame!=null;overlay.invalidate();}
    void dispose(){if(frame!=null){frame.recycle();frame=null;}frameMode=false;}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);layoutContent();}
    private void layoutContent(){
        if(project==null||getWidth()<1||getHeight()<1)return;
        float w=getWidth(),h=getHeight(),margin=8*d,side=Math.max(1,Math.min(w-2*margin,h-2*margin));
        canvas.set((w-side)/2,(h-side)/2,(w+side)/2,(h+side)/2);
        float sourceScale=Math.min((w-2*margin)/sw,(h-2*margin)/sh);
        float ww=sw*sourceScale,hh=sh*sourceScale;source.set((w-ww)/2,(h-hh)/2,(w+ww)/2,(h+hh)/2);
        cropBox.set(source.left+ww*project.left/100f,source.top+hh*project.top/100f,source.right-ww*project.right/100f,source.bottom-hh*project.bottom/100f);
        if(crop){full.set(source);region.set(source);}
        else{
            float cw=sw*(100-project.left-project.right)/100f,ch=sh*(100-project.top-project.bottom)/100f;
            float[] f=StudioMath.fit(Math.max(1,cw),Math.max(1,ch),project.fill,project.anchorX,project.anchorY);
            region.set(canvas.left+f[0]*side/512,canvas.top+f[1]*side/512,canvas.left+f[2]*side/512,canvas.top+f[3]*side/512);
            float sx=region.width()/cw,sy=region.height()/ch;
            full.set(region.left-sw*project.left/100f*sx,region.top-sh*project.top/100f*sy,region.left-sw*project.left/100f*sx+sw*sx,region.top-sh*project.top/100f*sy+sh*sy);
        }
        Matrix m=new Matrix();m.setRectToRect(new RectF(0,0,w,h),full,Matrix.ScaleToFit.FILL);texture.setTransform(m);overlay.invalidate();
    }
    void outside(Canvas c,RectF r,int color){p.setColor(color);c.drawRect(0,0,getWidth(),Math.max(0,r.top),p);c.drawRect(0,r.bottom,getWidth(),getHeight(),p);c.drawRect(0,r.top,r.left,r.bottom,p);c.drawRect(r.right,r.top,getWidth(),r.bottom,p);}
    void checker(Canvas c,RectF r){c.save();c.clipRect(r);int tile=Math.max(1,(int)(9*d));for(float y=r.top;y<r.bottom;y+=tile)for(float x=r.left;x<r.right;x+=tile){p.setColor((((int)((x-r.left)/tile)+(int)((y-r.top)/tile))&1)==0?0xff333333:0xff454545);c.drawRect(x,y,x+tile,y+tile,p);}c.restore();}
    void border(Canvas c,RectF r,int color,float stroke){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke*d);p.setColor(color);c.drawRect(r,p);p.setStyle(Paint.Style.FILL);}
    void textOverlay(Canvas c){if(project.text.trim().isEmpty())return;c.save();c.clipRect(canvas);c.translate(canvas.left,canvas.top);c.scale(canvas.width()/512,canvas.height()/512);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);String[] lines=project.text.trim().split("\\n",5);float y=475-(lines.length-1)*46;
        for(String line:lines){p.setTextSize(42);p.setTextSize(Math.min(42,42*470/Math.max(1,p.measureText(line))));p.setColor(Color.BLACK);p.setStrokeWidth(6);p.setStyle(Paint.Style.STROKE);c.drawText(line,256,y,p);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawText(line,256,y,p);y+=46;}p.setTextAlign(Paint.Align.LEFT);c.restore();}
    final class Overlay extends View{
        Overlay(Context c){super(c);}
        @Override protected void onDraw(Canvas c){
            if(project==null)return;RectF clip=crop?source:canvas;
            if(frameMode&&frame!=null&&!frame.isRecycled()){c.save();c.clipRect(clip);p.setColor(background);c.drawRect(clip,p);p.setColor(Color.WHITE);c.drawBitmap(frame,null,full,p);c.restore();}
            outside(c,clip,background);
            if(crop){
                c.save();c.clipRect(source);outside(c,cropBox,0x99000000);c.restore();
                border(c,cropBox,Color.WHITE,1.1f);p.setColor(0x88ffffff);p.setStrokeWidth(d*.65f);
                for(int i=1;i<3;i++){float x=cropBox.left+cropBox.width()*i/3,y=cropBox.top+cropBox.height()*i/3;c.drawLine(x,cropBox.top,x,cropBox.bottom,p);c.drawLine(cropBox.left,y,cropBox.right,y,p);}
                p.setColor(accent);p.setStrokeWidth(3*d);p.setStrokeCap(Paint.Cap.ROUND);
                for(int i=0;i<2;i++)for(int j=0;j<2;j++){float x=i==0?cropBox.left:cropBox.right,y=j==0?cropBox.top:cropBox.bottom;float len=Math.min(15*d,Math.min(cropBox.width(),cropBox.height())/3);c.drawLine(x,y,x+(i==0?len:-len),y,p);c.drawLine(x,y,x,y+(j==0?len:-len),p);}
                p.setStrokeCap(Paint.Cap.BUTT);
            }else{
                if(!project.fill){RectF visible=new RectF(region);if(visible.intersect(canvas)){checker(c,new RectF(canvas.left,canvas.top,canvas.right,visible.top));checker(c,new RectF(canvas.left,visible.bottom,canvas.right,canvas.bottom));checker(c,new RectF(canvas.left,visible.top,visible.left,visible.bottom));checker(c,new RectF(visible.right,visible.top,canvas.right,visible.bottom));}}
                border(c,canvas,0xff666666,.7f);textOverlay(c);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(project==null)return false;float x=e.getX(),y=e.getY();
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                if(crop){if(x<source.left-22*d||x>source.right+22*d||y<source.top-22*d||y>source.bottom+22*d)return false;
                    gesture=0;float tol=22*d;
                    if(Math.abs(x-cropBox.left)<tol)gesture|=1;else if(Math.abs(x-cropBox.right)<tol)gesture|=2;
                    if(Math.abs(y-cropBox.top)<tol)gesture|=4;else if(Math.abs(y-cropBox.bottom)<tol)gesture|=8;
                    if(gesture==0&&cropBox.contains(x,y))gesture=16;if(gesture==0)return false;
                }else{if(!project.fill||!canvas.contains(x,y))return false;gesture=32;}
                downX=x;downY=y;left=project.left;right=project.right;top=project.top;bottom=project.bottom;ax=project.anchorX;ay=project.anchorY;listener.begin();getParent().requestDisallowInterceptTouchEvent(true);return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&gesture!=0){
                int dx=Math.round((x-downX)*100/source.width()),dy=Math.round((y-downY)*100/source.height());
                if(gesture==16){int mx=Math.max(-left,Math.min(right,dx)),my=Math.max(-top,Math.min(bottom,dy));project.left=left+mx;project.right=right-mx;project.top=top+my;project.bottom=bottom-my;}
                else if(gesture==32){float ex=Math.max(0,region.width()-canvas.width()),ey=Math.max(0,region.height()-canvas.height());if(ex>1)project.anchorX=Math.max(0,Math.min(1,ax-(x-downX)/ex));if(ey>1)project.anchorY=Math.max(0,Math.min(1,ay-(y-downY)/ey));}
                else {if((gesture&1)!=0)project.left=Math.max(0,Math.min(95-right,left+dx));if((gesture&2)!=0)project.right=Math.max(0,Math.min(95-left,right-dx));if((gesture&4)!=0)project.top=Math.max(0,Math.min(95-bottom,top+dy));if((gesture&8)!=0)project.bottom=Math.max(0,Math.min(95-top,bottom-dy));}
                layoutContent();listener.changed(false);return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){if(gesture!=0){gesture=0;listener.changed(true);}performClick();return true;}return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
