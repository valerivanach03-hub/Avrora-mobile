package com.avrora.mobile;

import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.view.accessibility.AccessibilityManager;
import android.content.Context;
import android.widget.*;
import android.webkit.WebView;

/** Collapse only browser chrome, never Android's own system navigation. */
final class DynamicChrome {
    private final MainActivity a;
    private final View top,bottom;
    private final FrameLayout overlay;
    private final View progress;
    private boolean reserved,securityReserved,topInsetOpen=true;
    private final int topHeight,bottomHeight;
    private ValueAnimator motion;
    private float openness=1f;
    private final Button handle;
    private final AccessibilityManager accessibility;
    private boolean hidden,transitioning,closed,tracking,decided;
    private int token,startScroll,pointer=-1;
    private float startX,startY,dx,dy;
    private WebView owner;

    DynamicChrome(MainActivity a,View top,View bottom){
        this.a=a;this.top=top;this.bottom=bottom;
        topHeight=slotHeight(top);bottomHeight=slotHeight(bottom);
        progress=a.progress;
        // Bottom chrome floats over the page. Top chrome has a synchronized
        // content inset so sticky website headers never sit under the address bar.
        FrameLayout.LayoutParams topParams=overlayParams(top,Gravity.TOP);
        FrameLayout.LayoutParams bottomParams=overlayParams(bottom,Gravity.BOTTOM);
        overlay=new FrameLayout(a);
        overlay.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        overlay.setClipChildren(true);
        a.root.removeView(top);a.root.removeView(bottom);
        a.root.removeView(progress);a.root.removeView(a.frame);
        a.root.addView(overlay,new LinearLayout.LayoutParams(-1,0,1));
        overlay.addView(a.frame,new FrameLayout.LayoutParams(-1,-1));
        overlay.addView(top,topParams);
        overlay.addView(bottom,bottomParams);
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-1,a.dp(2),Gravity.TOP);
        pp.topMargin=topHeight;overlay.addView(progress,pp);
        // Child drawing order keeps chrome above the page without an outer shadow.
        top.setElevation(0f);bottom.setElevation(0f);progress.setElevation(0f);
        bottom.setClipToOutline(true);
        setReserved(true,false);
        accessibility=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        handle=a.button("⌃",this::showAnimated);
        handle.setTextSize(18);handle.setContentDescription("Показать панели браузера");
        handle.setMinimumHeight(0);handle.setMinHeight(0);handle.setMinimumWidth(0);handle.setMinWidth(0);
        handle.setPadding(0,0,0,0);android.graphics.drawable.GradientDrawable handleBg=a.rounded(a.amoled()?0xb3040607:0xb314212b,20);handleBg.setStroke(a.dp(1),a.amoled()?0x4055d6d5:0x5055d6d5);handle.setBackground(handleBg);
        // The reveal control is a floating child of the page, not a row
        // in the root layout: it must never reserve a full-width strip.
        handle.setElevation(0f);handle.setStateListAnimator(null);handle.setClipToOutline(true);
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(a.dp(76),a.dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        // Keep the reveal control above common fixed website bottom menus.
        hp.bottomMargin=a.dp(80);overlay.addView(handle,hp);
        handle.setVisibility(View.INVISIBLE);
    }
    private int slotHeight(View v){
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
        return (lp.height>0?lp.height:a.dp(48))+lp.topMargin+lp.bottomMargin;
    }
    private FrameLayout.LayoutParams overlayParams(View v,int gravity){
        LinearLayout.LayoutParams old=(LinearLayout.LayoutParams)v.getLayoutParams();
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,old.height>0?old.height:a.dp(48),gravity);
        lp.setMargins(old.leftMargin,old.topMargin,old.rightMargin,old.bottomMargin);
        return lp;
    }
    // Keep the address bar separate from sticky site headers. The bottom
    // toolbar floats even while leaving or entering Home; only a native
    // security warning needs a reserved bottom action area.
    void setReserved(boolean value,boolean security){
        reserved=value;securityReserved=security;
        updateContentInsets();
        if(reserved||topInsetOpen)a.frame.setTranslationY(0f);
    }
    private void updateContentInsets(){
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)a.frame.getLayoutParams();
        int t=(reserved||topInsetOpen)?topHeight+a.dp(2):0;
        int b=securityReserved?bottomHeight:0;
        if(lp.topMargin!=t||lp.bottomMargin!=b){
            lp.topMargin=t;lp.bottomMargin=b;
            a.frame.setLayoutParams(lp);
        }
    }
    private void showHandle(){
        handle.setVisibility(View.VISIBLE);
    }
    private void hideHandle(){
        handle.setVisibility(View.INVISIBLE);handle.setAlpha(1f);handle.setScaleX(1f);handle.setScaleY(1f);handle.setTranslationY(0f);
    }
    private boolean eligible(WebView v){
        return !closed&&!reserved&&a.dynamicNavigation&&!a.destroying&&!a.stopped&&v!=null&&v==a.active&&a.current!=null&&a.current.web==v
            &&!a.current.showingHome&&!a.current.homeRequested&&!a.current.url.isEmpty()&&a.current.securityError.isEmpty()
            &&a.secureUrl(v.getUrl())&&!a.address.hasFocus()
            &&(accessibility==null||!accessibility.isTouchExplorationEnabled());
    }
    boolean allowsPullRefresh(){return !hidden&&!transitioning;}
    void touch(WebView v,MotionEvent e){
        if(v!=a.active)return;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                resetGesture();if(!eligible(v)||transitioning)return;
                float x=e.getX();if(x<a.dp(24)||x>v.getWidth()-a.dp(24))return;
                WebView.HitTestResult hit=v.getHitTestResult();
                if(hit!=null&&hit.getType()==WebView.HitTestResult.EDIT_TEXT_TYPE)return;
                owner=v;tracking=true;pointer=e.getPointerId(0);startX=e.getRawX();startY=e.getRawY();startScroll=v.getScrollY();return;
            case MotionEvent.ACTION_MOVE:
                if(!tracking||decided||owner!=v)return;
                if(e.getPointerCount()!=1||e.findPointerIndex(pointer)<0||!eligible(v)){resetGesture();return;}
                dx=e.getRawX()-startX;dy=e.getRawY()-startY;
                if(Math.abs(dx)>a.dp(18)&&Math.abs(dx)>Math.abs(dy)*1.3f){resetGesture();return;}
                decide(v.getScrollY());return;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                resetGesture();return;
        }
    }
    void scrolled(WebView v,int y){
        if(v!=a.active||closed||transitioning)return;
        if(tracking&&owner==v&&!decided&&eligible(v))decide(y);
        // Flinging or a page layout change must never hide the controls.
    }
    private void decide(int y){
        int action=ChromeScrollPolicy.adaptiveDecision(hidden,dx,dy,y-startScroll,a.dp(36),a.dp(24),a.dp(72));
        if(action==ChromeScrollPolicy.NONE)return;
        decided=true;tracking=false;
        if(action==ChromeScrollPolicy.HIDE)hide();
        else showAnimated();
    }
    private void resetGesture(){tracking=decided=false;owner=null;pointer=-1;dx=dy=0;}
    private static float clamp(float x){return Math.max(0f,Math.min(1f,x));}
    private void render(float fraction){
        openness=clamp(fraction);
        // Keep a full-size page during motion. Translate its surface together
        // with the top toolbar so the page's top edge follows the toolbar.
        // No per-frame WebView layout and no overlap with the address field.
        float inset=topHeight+a.dp(2);
        a.frame.setTranslationY(!reserved&&!topInsetOpen?inset*openness:0f);
        top.setTranslationY(-topHeight*(1f-openness));
        progress.setTranslationY(-inset*(1f-openness));
        top.setAlpha(openness);

        // A short fade and small inward slide, rather than compressing icons
        // or moving the oval outside the screen.
        bottom.setTranslationY(-a.dp(8)*(1f-openness));
        bottom.setScaleX(1f);bottom.setScaleY(1f);
        bottom.setAlpha(openness);

        float reveal=clamp((.75f-openness)/.75f);
        if(reveal>0f){
            if(handle.getVisibility()!=View.VISIBLE)showHandle();
            handle.setAlpha(reveal);
            handle.setScaleX(1f);handle.setScaleY(1f);
            handle.setTranslationY(a.dp(6)*(1f-reveal));
        }else if(handle.getVisibility()==View.VISIBLE)hideHandle();
    }
    private void finish(boolean open){
        // Commit the final viewport size and clear the temporary translation
        // in the same UI pass, keeping the page's top edge in place.
        topInsetOpen=open;updateContentInsets();
        render(open?1f:0f);
        a.frame.setTranslationY(0f);
        top.setVisibility(open?View.VISIBLE:View.INVISIBLE);
        bottom.setVisibility(open?View.VISIBLE:View.INVISIBLE);
        if(open)hideHandle();else {showHandle();handle.setAlpha(1f);handle.setTranslationY(0f);}
        hidden=!open;transitioning=false;
    }
    private void cancelMotion(){
        ++token;
        if(motion!=null){motion.cancel();motion=null;}
    }
    private void animateTo(boolean open){
        if(closed)return;
        float target=open?1f:0f;
        cancelMotion();hidden=!open;transitioning=true;
        // Use the full viewport for both directions during motion. At the
        // start of collapse the translation compensates for the released
        // inset; at the end of expansion the inset takes its place.
        topInsetOpen=false;updateContentInsets();
        render(openness);
        top.setVisibility(View.VISIBLE);bottom.setVisibility(View.VISIBLE);
        float distance=Math.abs(target-openness);
        if(distance<.001f){finish(open);return;}
        final int id=token;
        ValueAnimator anim=ValueAnimator.ofFloat(openness,target);motion=anim;
        anim.setDuration(Math.max(60L,Math.round((open?220f:190f)*distance)));
        anim.setInterpolator(new PathInterpolator(.2f,0f,.25f,1f));
        anim.addUpdateListener(value->{if(!closed&&id==token)render((Float)value.getAnimatedValue());});
        anim.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){
                if(closed||id!=token)return;
                motion=null;finish(open);
            }
        });
        anim.start();
    }
    private void hide(){
        if(hidden||transitioning||!eligible(a.active)||top.getHeight()==0||bottom.getHeight()==0)return;
        animateTo(false);
    }
    private void showAnimated(){
        if(closed||!hidden)return;
        animateTo(true);
    }
    void showImmediately(){
        if(closed)return;
        resetGesture();cancelMotion();finish(true);
    }
    void close(){showImmediately();closed=true;}
}
