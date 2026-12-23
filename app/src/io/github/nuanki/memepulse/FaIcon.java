package io.github.nuanki.memepulse;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Official Font Awesome Free 6.7.2 Solid glyphs. The bundled TTF is licensed under SIL OFL. */
final class FaIcon extends Drawable {
    static final int MENU=0xf0c9, BACK=0xf060, SYNC=0xf021,
        UNDO=0xf0e2, REDO=0xf01e, PLAY=0xf04b, PAUSE=0xf04c,
        PREVIOUS_FRAME=0xf048, NEXT_FRAME=0xf051, CLOCK=0xf017,
        CROP=0xf565, FILM=0xf008, MUSIC=0xf001, TEXT=0xf031,
        PLUS=0xf067, CHECK=0xf00c, CHEVRON_LEFT=0xf053, CHEVRON_RIGHT=0xf054,
        CHEVRON_DOWN=0xf078, VOLUME=0xf028;
    static final int[] TOOLS={CLOCK,CROP,FILM,MUSIC,TEXT};
    private static Typeface font;
    private static synchronized Typeface font(Context context) {
        if(font==null)font=Typeface.createFromAsset(context.getApplicationContext().getAssets(),"fonts/fa-solid-900.ttf");
        return font;
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect glyphBounds=new Rect();
    private final String glyph;
    private final int size;
    private final boolean mirror;
    FaIcon(Context c,int code,int color,int size){this(c,code,color,size,false);}
    FaIcon(Context c,int code,int color,int size,boolean rtl){
        this.size=size;
        mirror=rtl&&(code==BACK||code==CHEVRON_LEFT||code==CHEVRON_RIGHT);
        glyph=new String(Character.toChars(code));
        paint.setTypeface(font(c));paint.setTextSize(1000f);paint.setColor(color);
        paint.getTextBounds(glyph,0,glyph.length(),glyphBounds);
    }
    @Override public void draw(Canvas canvas) {
        Rect b=getBounds();
        if(b.isEmpty()||glyphBounds.isEmpty())return;
        float scale=Math.min(b.width()/(float)glyphBounds.width(),b.height()/(float)glyphBounds.height());
        int save=canvas.save();
        canvas.translate(b.exactCenterX(),b.exactCenterY());
        canvas.scale(mirror?-scale:scale,scale);
        canvas.drawText(glyph,-glyphBounds.exactCenterX(),-glyphBounds.exactCenterY(),paint);
        canvas.restoreToCount(save);
    }
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
