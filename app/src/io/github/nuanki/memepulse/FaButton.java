package io.github.nuanki.memepulse;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.Button;

/** Inline glyphs remain part of the native centered text layout, including wrapping and RTL. */
final class FaButton extends Button {
    FaButton(Context context){super(context);}
    void setUiLabel(String label){
        int glyph=0;boolean end=false;String plain=label;
        if(label.startsWith("＋ ")){glyph=FaIcon.PLUS;plain=label.substring(2);}
        else if(label.startsWith("‹ ")){glyph=FaIcon.CHEVRON_LEFT;plain=label.substring(2);}
        else if(label.endsWith(" ›")){glyph=FaIcon.CHEVRON_RIGHT;plain=label.substring(0,label.length()-2);end=true;}
        else if(label.endsWith(" ✓")){glyph=FaIcon.CHECK;plain=label.substring(0,label.length()-2);end=true;}
        if(glyph==0){setText(label);return;}
        SpannableString styled=new SpannableString(end?plain+"\ufffc":"\ufffc"+plain);
        int start=end?plain.length():0;
        styled.setSpan(new IconSpan(glyph,end),start,start+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        setText(styled);setContentDescription(plain);
    }
    private final class IconSpan extends ReplacementSpan {
        private final int glyph;private final boolean end;
        IconSpan(int glyph,boolean end){this.glyph=glyph;this.end=end;}
        private int size(Paint p){return Math.max(1,Math.round(p.getTextSize()*.95f));}
        private int gap(Paint p){return Math.round(p.getTextSize()*.42f);}
        @Override public int getSize(Paint p,CharSequence s,int start,int end,Paint.FontMetricsInt fm){return size(p)+gap(p);}
        @Override public void draw(Canvas c,CharSequence s,int start,int end,float x,int top,int y,int bottom,Paint p){
            int size=size(p),left=Math.round(x)+(this.end?gap(p):0);
            Paint.FontMetrics f=p.getFontMetrics();
            int t=Math.round(y+(f.ascent+f.descent-size)/2f);
            FaIcon icon=new FaIcon(getContext(),glyph,p.getColor(),size,getLayoutDirection()==LAYOUT_DIRECTION_RTL);
            icon.setBounds(left,t,left+size,t+size);icon.draw(c);
        }
    }
}
