package io.github.nuanki.memepulse;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** Native property motion. Never animates layout dimensions or overrides system timing. */
final class Motion {
    enum Change { NONE, ENTER, BACK, UPDATE }
    static final int ENTER_MS=250, EXIT_MS=160, UPDATE_MS=160, PRESS_MS=90, RELEASE_MS=160;
    private static final PathInterpolator OUT=new PathInterpolator(.05f,.7f,.1f,1f);
    private static final PathInterpolator STANDARD=new PathInterpolator(.2f,0f,0f,1f);
    private static final PathInterpolator IN=new PathInterpolator(.3f,0f,1f,1f);
    static boolean enabled(boolean reduce){return !reduce&&ValueAnimator.areAnimatorsEnabled();}
    static void reset(View v){v.animate().cancel();v.setAlpha(1);v.setTranslationX(0);v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);}
    /** Cancel interrupted transitions, keep at most one destination + one outgoing view.
        The incoming opaque page intercepts taps; old content is hidden from accessibility. */
    static void show(FrameLayout host,View next,Change change,boolean reduce,float distance){
        View old=host.getChildCount()==0?null:host.getChildAt(host.getChildCount()-1);
        for(int i=host.getChildCount()-1;i>=0;i--){
            View child=host.getChildAt(i);reset(child);
            if(child!=old)host.removeViewAt(i);
        }
        if(old==null||change==Change.NONE||!enabled(reduce)){
            host.removeAllViews();host.addView(next,new FrameLayout.LayoutParams(-1,-1));return;
        }
        old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        disableInteraction(old);
        next.setClickable(true);next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int rtl=host.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL?-1:1;
        float offset=change==Change.ENTER?distance*rtl:change==Change.BACK?-distance*rtl:0;
        next.setAlpha(0);next.setTranslationX(offset);
        host.addView(next,new FrameLayout.LayoutParams(-1,-1));
        int duration=change==Change.UPDATE?UPDATE_MS:ENTER_MS;
        // Outgoing page remains the visual background during the crossfade.
        // No fade-to-blank or per-frame layout recalculation.
        if(offset!=0)old.animate().translationX(-offset*.25f).setDuration(EXIT_MS).setInterpolator(IN).start();
        next.animate().alpha(1).translationX(0).setDuration(duration).setInterpolator(OUT).withEndAction(()->{
            if(old.getParent()==host&&host.indexOfChild(old)<host.indexOfChild(next))host.removeView(old);
            next.setClickable(false);next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }).start();
    }
    private static void disableInteraction(View v){
        v.setClickable(false);v.setLongClickable(false);v.setFocusable(false);
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)disableInteraction(group.getChildAt(i));}
    }
    static void reveal(View view,boolean reduce){
        if(!enabled(reduce)){view.setAlpha(1);return;}
        view.animate().cancel();view.setAlpha(0f);view.animate().alpha(1f).setDuration(UPDATE_MS).setInterpolator(OUT).start();
    }
    static void contentChange(View view,boolean reduce,float distance){
        reset(view);if(!enabled(reduce))return;
        view.setAlpha(.72f);view.setTranslationY(distance);
        view.animate().alpha(1f).translationY(0f).setDuration(UPDATE_MS).setInterpolator(OUT).start();
    }
    static void previewStep(View view,boolean reduce,float offset){
        reset(view);if(!enabled(reduce))return;
        view.setAlpha(.82f);view.setTranslationX(offset);
        view.animate().alpha(1).translationX(0).setDuration(UPDATE_MS).setInterpolator(OUT).start();
    }
    private static AnimatorSet scale(View v,float end,int duration,PathInterpolator easing){
        AnimatorSet a=new AnimatorSet();a.playTogether(ObjectAnimator.ofFloat(v,View.SCALE_X,end),ObjectAnimator.ofFloat(v,View.SCALE_Y,end));
        a.setDuration(duration);a.setInterpolator(easing);return a;
    }
    static void press(View v,boolean reduce,float factor){
        if(!enabled(reduce)){v.setStateListAnimator(null);v.setScaleX(1);v.setScaleY(1);return;}
        StateListAnimator a=new StateListAnimator();
        a.addState(new int[]{android.R.attr.state_enabled,android.R.attr.state_pressed},scale(v,factor,PRESS_MS,STANDARD));
        a.addState(new int[]{},scale(v,1,RELEASE_MS,OUT));v.setStateListAnimator(a);v.jumpDrawablesToCurrentState();
    }
}
