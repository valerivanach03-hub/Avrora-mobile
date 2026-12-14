package com.avrora.mobile;

import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.content.Context;
import android.widget.*;
import android.webkit.WebView;

/** Collapse only browser chrome, never Android's own system navigation. */
final class DynamicChrome {
    private final MainActivity a;
    private final View top,bottom;
    private final Button handle;
    private final AccessibilityManager accessibility;
    private boolean hidden,transitioning,closed,tracking,decided;
    private int token,startScroll,pointer=-1;
    private float startX,startY,dx,dy;
    private WebView owner;

    DynamicChrome(MainActivity a,View top,View bottom){
        this.a=a;this.top=top;this.bottom=bottom;
        accessibility=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        handle=a.button("⌃",this::showImmediately);
        handle.setTextSize(18);handle.setContentDescription("Показать панели браузера");
        handle.setMinimumHeight(0);handle.setMinHeight(0);handle.setMinimumWidth(0);handle.setMinWidth(0);
        handle.setPadding(0,0,0,0);android.graphics.drawable.GradientDrawable handleBg=a.rounded(a.amoled()?0xb3040607:0xb314212b,20);handleBg.setStroke(a.dp(1),a.amoled()?0x4055d6d5:0x5055d6d5);handle.setBackground(handleBg);
        // The reveal control is a floating child of the page, not a row
        // in the root layout: it must never reserve a full-width strip.
        handle.setElevation(a.dp(6));
        handle.setVisibility(View.GONE);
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
        handle.setVisibility(View.GONE);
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
    private void resetView(View v){v.animate().cancel();v.setAlpha(1f);v.setTranslationY(0);}
    private void hide(){
        if(hidden||transitioning||!eligible(a.active)||top.getHeight()==0||bottom.getHeight()==0)return;
        hidden=true;transitioning=true;final int id=++token;
        top.animate().alpha(0f).translationY(-top.getHeight()).setDuration(160).start();
        bottom.animate().alpha(0f).translationY(bottom.getHeight()).setDuration(160).withEndAction(()->{
            if(closed||id!=token||!hidden)return;
            top.setVisibility(View.GONE);bottom.setVisibility(View.GONE);
            top.setAlpha(1f);top.setTranslationY(0);bottom.setAlpha(1f);bottom.setTranslationY(0);
            showHandle();transitioning=false;
        }).start();
    }
    private void showAnimated(){
        if(!hidden||transitioning){showImmediately();return;}
        hidden=false;transitioning=true;final int id=++token;
        hideHandle();top.setVisibility(View.VISIBLE);bottom.setVisibility(View.VISIBLE);
        top.setAlpha(0f);bottom.setAlpha(0f);
        top.setTranslationY(-a.dp(54));bottom.setTranslationY(a.dp(53));
        top.animate().alpha(1f).translationY(0).setDuration(160).start();
        bottom.animate().alpha(1f).translationY(0).setDuration(160).withEndAction(()->{if(!closed&&id==token)transitioning=false;}).start();
    }
    void showImmediately(){
        if(closed)return;
        resetGesture();++token;hidden=false;transitioning=false;
        resetView(top);resetView(bottom);
        top.setVisibility(View.VISIBLE);bottom.setVisibility(View.VISIBLE);hideHandle();
    }
    void close(){showImmediately();closed=true;}
}
