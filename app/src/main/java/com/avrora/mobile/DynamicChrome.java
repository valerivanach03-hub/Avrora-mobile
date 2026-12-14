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
    private final FrameLayout topSlot,bottomSlot;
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
        topSlot=wrap(top,topHeight,Gravity.BOTTOM);bottomSlot=wrap(bottom,bottomHeight,Gravity.TOP);
        accessibility=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        handle=a.button("⌃",this::showAnimated);
        handle.setTextSize(18);handle.setContentDescription("Показать панели браузера");
        handle.setMinimumHeight(0);handle.setMinHeight(0);handle.setMinimumWidth(0);handle.setMinWidth(0);
        handle.setPadding(0,0,0,0);android.graphics.drawable.GradientDrawable handleBg=a.rounded(a.amoled()?0xb3040607:0xb314212b,20);handleBg.setStroke(a.dp(1),a.amoled()?0x4055d6d5:0x5055d6d5);handle.setBackground(handleBg);
        // The reveal control is a floating child of the page, not a row
        // in the root layout: it must never reserve a full-width strip.
        handle.setElevation(a.dp(6));
        handle.setVisibility(View.GONE);
    }
    // Keep the 48dp toolbar contents intact while their clipped slots resize.
    // The WebView gains/loses available space gradually, not in a final jump.
    private int slotHeight(View v){
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
        return (lp.height>0?lp.height:a.dp(48))+lp.topMargin+lp.bottomMargin;
    }
    private FrameLayout wrap(View v,int height,int gravity){
        LinearLayout.LayoutParams old=(LinearLayout.LayoutParams)v.getLayoutParams();
        int index=a.root.indexOfChild(v);
        a.root.removeView(v);
        FrameLayout slot=new FrameLayout(a);
        slot.setClipChildren(true);slot.setClipToPadding(true);
        FrameLayout.LayoutParams child=new FrameLayout.LayoutParams(-1,old.height>0?old.height:a.dp(48),gravity);
        child.setMargins(old.leftMargin,old.topMargin,old.rightMargin,old.bottomMargin);
        slot.addView(v,child);
        a.root.addView(slot,index,new LinearLayout.LayoutParams(-1,height));
        return slot;
    }
    private void showHandle(){
        if(handle.getParent()!=a.frame){
            if(handle.getParent() instanceof ViewGroup)((ViewGroup)handle.getParent()).removeView(handle);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(a.dp(76),a.dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            lp.bottomMargin=a.dp(6);
            a.frame.addView(handle,lp);
        }
        handle.bringToFront();handle.setVisibility(View.VISIBLE);
    }
    private void hideHandle(){
        handle.setVisibility(View.GONE);handle.setAlpha(1f);handle.setScaleX(1f);handle.setScaleY(1f);
        if(handle.getParent() instanceof ViewGroup)((ViewGroup)handle.getParent()).removeView(handle);
    }
    private boolean eligible(WebView v){
        return !closed&&a.dynamicNavigation&&!a.destroying&&!a.stopped&&v!=null&&v==a.active&&a.current!=null&&a.current.web==v
            &&!a.current.showingHome&&!a.current.homeRequested&&!a.current.url.isEmpty()&&a.current.securityError.isEmpty()
            &&a.secureUrl(v.getUrl())&&v.getProgress()==100&&!a.address.hasFocus()
            &&(accessibility==null||!accessibility.isTouchExplorationEnabled());
    }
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
        int action=ChromeScrollPolicy.decision(hidden,dx,dy,y-startScroll,a.dp(36),a.dp(24));
        if(action==ChromeScrollPolicy.NONE)return;
        decided=true;tracking=false;
        if(action==ChromeScrollPolicy.HIDE)hide();
        else showAnimated();
    }
    private void resetGesture(){tracking=decided=false;owner=null;pointer=-1;dx=dy=0;}
    private void setHeight(View slot,int height){
        ViewGroup.LayoutParams lp=slot.getLayoutParams();
        if(lp.height!=height){lp.height=height;slot.setLayoutParams(lp);}
    }
    private static float clamp(float x){return Math.max(0f,Math.min(1f,x));}
    private void render(float fraction){
        openness=clamp(fraction);
        setHeight(topSlot,Math.round(topHeight*openness));
        setHeight(bottomSlot,Math.round(bottomHeight*openness));
        top.setAlpha(clamp(openness*1.35f));
        bottom.setAlpha(clamp((openness-.13f)/.87f));
        bottom.setScaleX(.30f+.70f*openness);
        // Fade in the floating control only near the collapsed state.
        float reveal=clamp((.40f-openness)/.40f);
        if(reveal>0f){
            if(handle.getParent()!=a.frame)showHandle();
            handle.setAlpha(reveal);handle.setScaleX(.86f+.14f*reveal);handle.setScaleY(.86f+.14f*reveal);
        }else if(handle.getParent()!=null)hideHandle();
    }
    private void finish(boolean open){
        render(open?1f:0f);
        topSlot.setVisibility(open?View.VISIBLE:View.GONE);
        bottomSlot.setVisibility(open?View.VISIBLE:View.GONE);
        if(open)hideHandle();else {showHandle();handle.setAlpha(1f);handle.setScaleX(1f);handle.setScaleY(1f);}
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
        topSlot.setVisibility(View.VISIBLE);bottomSlot.setVisibility(View.VISIBLE);
        float distance=Math.abs(target-openness);
        if(distance<.001f){finish(open);return;}
        final int id=token;
        ValueAnimator anim=ValueAnimator.ofFloat(openness,target);motion=anim;
        anim.setDuration(Math.max(80L,Math.round((open?320f:280f)*distance)));
        anim.setInterpolator(new PathInterpolator(.25f,.10f,.20f,1f));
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
