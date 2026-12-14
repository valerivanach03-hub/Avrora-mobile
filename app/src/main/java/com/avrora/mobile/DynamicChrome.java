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
    private boolean reserved,securityReserved;
    private long lastTopTransitionEnd;
    private final int topHeight,bottomHeight;
    private final int gestureEdge,gestureHorizontal,lowerCancel,lowerHide,topSwipe,topScroll,nestedSwipe,progressHeight;
    private final PathInterpolator easing=new PathInterpolator(.2f,0f,.25f,1f);
    private ValueAnimator motion,lowerMotion;
    private float lowerOpenness=1f;
    private boolean manualLower,lowerOpen=true,lowerGestureCandidate,lowerGestureConsumed,lowerStartedOnBar;
    private float lowerStartX,lowerStartY;
    private int lowerToken;
    private float openness=1f;
    private final Button handle;
    private static final long HANDLE_IDLE_MS=2000L;
    private boolean handleTouching,handleFading;
    private int handleToken;
    private final Runnable handleIdle=this::fadeIdleHandle;
    private final AccessibilityManager accessibility;
    private boolean hidden,transitioning,closed,tracking,decided;
    private int token,startScroll,pointer=-1;
    private float startX,startY,dx,dy;
    private WebView owner;

    DynamicChrome(MainActivity a,View top,View bottom){
        this.a=a;this.top=top;this.bottom=bottom;
        topHeight=slotHeight(top);bottomHeight=slotHeight(bottom);
        gestureEdge=a.dp(24);gestureHorizontal=a.dp(18);lowerCancel=a.dp(12);lowerHide=a.dp(36);
        topSwipe=a.dp(56);topScroll=a.dp(32);nestedSwipe=a.dp(96);progressHeight=a.dp(2);
        progress=a.progress;
        // Bottom chrome floats over the page. Top chrome has a synchronized
        // content inset so sticky website headers never sit under the address bar.
        FrameLayout.LayoutParams topParams=overlayParams(top,Gravity.TOP);
        FrameLayout.LayoutParams bottomParams=overlayParams(bottom,Gravity.BOTTOM);
        overlay=new FrameLayout(a){
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                int action=e.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){
                    lowerGestureConsumed=false;
                    handleTouching=true;
                    overlay.removeCallbacks(handleIdle);
                }
                try{
                if(lowerGestureConsumed){
                    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)lowerGestureConsumed=false;
                    return true;
                }
                // Observe upward gestures anywhere in browser content, even
                // inside nested scrolling containers. Only cancel a gesture
                // that started on the native bar, to prevent accidental clicks.
                if(lowerIntercept(e)){
                    MotionEvent cancel=MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
                    return true;
                }
                return super.dispatchTouchEvent(e);
                }finally{
                    // Reveal after dispatch so the first tap on a hidden
                    // button's old position remains a normal website tap.
                    if(action==MotionEvent.ACTION_DOWN)wakeHandle();
                    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                        handleTouching=false;
                        scheduleHandleIdle();
                    }
                }
            }
        };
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
        accessibility=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        handle=a.button("⌃",()->animateLower(true));
        handle.setTextSize(18);handle.setContentDescription("Показать нижнюю панель браузера");
        handle.setMinimumHeight(0);handle.setMinHeight(0);handle.setMinimumWidth(0);handle.setMinWidth(0);
        handle.setPadding(0,0,0,0);android.graphics.drawable.GradientDrawable handleBg=a.rounded(a.amoled()?0xb3040607:0xb314212b,20);handleBg.setStroke(a.dp(1),a.amoled()?0x4055d6d5:0x5055d6d5);handle.setBackground(handleBg);
        // The reveal control is a floating child of the page, not a row
        // in the root layout: it must never reserve a full-width strip.
        handle.setElevation(0f);handle.setStateListAnimator(null);handle.setClipToOutline(true);
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(a.dp(76),a.dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        // Keep the reveal control above common fixed website bottom menus.
        hp.bottomMargin=a.dp(80);overlay.addView(handle,hp);
        handle.setVisibility(View.INVISIBLE);
        handle.setOnFocusChangeListener((view,focused)->{
            if(focused)wakeHandle();else scheduleHandleIdle();
        });
        setReserved(true,false);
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
        boolean changed=reserved!=value||securityReserved!=security;
        reserved=value;securityReserved=security;
        if(changed&&reserved&&(hidden||transitioning)){resetGesture();cancelMotion();finish(true);}
        else updateContentInsets();
        syncLowerMode(false);
    }
    private void updateContentInsets(){
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)a.frame.getLayoutParams();
        int t=reserved?topHeight+progressHeight:Math.round((topHeight+progressHeight)*openness);
        int b=securityReserved?bottomHeight:0;
        if(lp.topMargin!=t||lp.bottomMargin!=b){
            lp.topMargin=t;lp.bottomMargin=b;
            a.frame.setLayoutParams(lp);
        }
    }
    private void showHandle(){
        handle.setVisibility(View.VISIBLE);
    }
    private void cancelHandleIdle(){
        overlay.removeCallbacks(handleIdle);
        ++handleToken;
        handleFading=false;
        handle.animate().cancel();
    }
    private boolean idleHandleEligible(){
        return !closed&&!a.stopped&&!a.destroying&&manualLower&&!lowerOpen&&lowerMotion==null;
    }
    private boolean keepHandleForAccessibility(){
        return handle.hasFocus()||(accessibility!=null&&accessibility.isTouchExplorationEnabled());
    }
    private void scheduleHandleIdle(){
        overlay.removeCallbacks(handleIdle);
        if(idleHandleEligible()&&!handleTouching&&!keepHandleForAccessibility()
                &&handle.getVisibility()==View.VISIBLE)overlay.postDelayed(handleIdle,HANDLE_IDLE_MS);
    }
    private void fadeIdleHandle(){
        if(!idleHandleEligible()||handleTouching||keepHandleForAccessibility())return;
        cancelHandleIdle();
        final int id=handleToken;
        handleFading=true;
        handle.animate().alpha(0f).setDuration(220L)
            .setInterpolator(easing)
            .withEndAction(()->{
                if(id!=handleToken)return;
                handleFading=false;
                if(!idleHandleEligible()||handleTouching)return;
                handle.setVisibility(View.INVISIBLE);
                handle.setEnabled(false);
            }).start();
    }
    private void wakeHandle(){
        if(!idleHandleEligible())return;
        if(!handleFading&&handle.getVisibility()==View.VISIBLE&&handle.getAlpha()>=.999f)return;
        cancelHandleIdle();
        if(handle.getVisibility()!=View.VISIBLE)handle.setAlpha(0f);
        showHandle();handle.setEnabled(true);
        handle.animate().alpha(1f).setDuration(150L)
            .setInterpolator(easing).start();
    }
    void suspendHandle(){
        handleTouching=false;resetGesture();lowerGestureCandidate=false;lowerGestureConsumed=false;
        cancelHandleIdle();
        if(lowerMotion!=null){cancelLower();finishLower(lowerOpen);}
    }
    void resumeHandle(){wakeHandle();scheduleHandleIdle();}
    private void hideHandle(){
        if(handle.getVisibility()!=View.INVISIBLE)handle.setVisibility(View.INVISIBLE);
        alpha(handle,1f);translationY(handle,0f);
    }
    // The lower bar is independent of the scroll-driven address bar.
    private boolean manualLowerMode(){
        return a.dynamicNavigation&&!securityReserved&&a.current!=null
            &&!a.current.homeRequested&&!a.current.url.isEmpty()
            &&a.current.securityError.isEmpty()&&a.secureUrl(a.current.url);
    }
    void pageChanged(){syncLowerMode(true);}
    private void syncLowerMode(boolean reset){
        boolean manual=manualLowerMode();
        if(manual!=manualLower||reset){
            manualLower=manual;
            lowerGestureCandidate=false;lowerGestureConsumed=false;
            settleLower(!manual);
        }
    }
    private void cancelLower(){
        ++lowerToken;
        if(lowerMotion!=null){lowerMotion.cancel();lowerMotion=null;}
    }
    private void renderLower(float value){
        lowerOpenness=clamp(value);
        alpha(bottom,lowerOpenness);
        float reveal=manualLower?1f-lowerOpenness:0f;
        if(reveal>0f){
            if(handle.getVisibility()!=View.VISIBLE)showHandle();
            alpha(handle,reveal);
        }else hideHandle();
    }
    private void finishLower(boolean open){
        lowerOpen=open;renderLower(open?1f:0f);
        bottom.setVisibility(open?View.VISIBLE:View.INVISIBLE);
        bottom.setImportantForAccessibility(open?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        handle.setEnabled(!open&&manualLower);
        if(!open)scheduleHandleIdle();
    }
    private void settleLower(boolean open){cancelHandleIdle();cancelLower();finishLower(open);}
    private void animateLower(boolean open){
        if(closed||!manualLower||lowerOpen==open)return;
        cancelHandleIdle();cancelLower();lowerOpen=open;
        bottom.setVisibility(View.VISIBLE);handle.setEnabled(false);
        float target=open?1f:0f;final int id=lowerToken;
        ValueAnimator anim=ValueAnimator.ofFloat(lowerOpenness,target);lowerMotion=anim;
        anim.setDuration(Math.max(60L,Math.round((open?180f:160f)*Math.abs(target-lowerOpenness))));
        anim.setInterpolator(easing);
        anim.addUpdateListener(value->{if(!closed&&id==lowerToken)renderLower((Float)value.getAnimatedValue());});
        anim.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){
                if(closed||id!=lowerToken)return;
                lowerMotion=null;finishLower(open);
            }
        });
        anim.start();
    }
    private boolean lowerIntercept(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                lowerGestureConsumed=false;
                lowerGestureCandidate=manualLower&&lowerOpen&&lowerMotion==null&&!closed
                    &&(accessibility==null||!accessibility.isTouchExplorationEnabled());
                if(!lowerGestureCandidate){lowerStartedOnBar=false;break;}
                lowerStartX=e.getX();lowerStartY=e.getY();
                lowerStartedOnBar=bottom.getVisibility()==View.VISIBLE
                    &&lowerStartX>=bottom.getLeft()&&lowerStartX<bottom.getRight()
                    &&lowerStartY>=bottom.getTop()&&lowerStartY<bottom.getBottom();
                break;
            case MotionEvent.ACTION_MOVE:
                if(lowerGestureCandidate){
                    float dx=e.getX()-lowerStartX,dy=e.getY()-lowerStartY;
                    if(e.getPointerCount()!=1||dy>lowerCancel||Math.abs(dx)>gestureHorizontal&&Math.abs(dx)>Math.abs(dy)*1.3f)lowerGestureCandidate=false;
                    else if(ChromeScrollPolicy.hideLower(dx,dy,lowerHide)){
                        lowerGestureCandidate=false;
                        animateLower(false);
                        // Preserve the site's scroll and the independent address
                        // bar gesture when the swipe started on page content.
                        if(lowerStartedOnBar){lowerGestureConsumed=true;resetGesture();return true;}
                    }
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                lowerGestureCandidate=false;break;
        }
        return false;
    }
    private boolean eligibleState(WebView v){
        return !closed&&!reserved&&a.dynamicNavigation&&!a.destroying&&!a.stopped&&v!=null&&v==a.active&&a.current!=null&&a.current.web==v
            &&!a.current.showingHome&&!a.current.homeRequested&&!a.current.url.isEmpty()&&a.current.securityError.isEmpty()
            &&!a.address.hasFocus()&&(accessibility==null||!accessibility.isTouchExplorationEnabled());
    }
    private boolean eligible(WebView v){
        return eligibleState(v)&&a.secureUrl(v.getUrl());
    }
    boolean allowsPullRefresh(){return !hidden&&!transitioning;}
    void touch(WebView v,MotionEvent e){
        if(v!=a.active)return;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                resetGesture();if(transitioning||android.os.SystemClock.uptimeMillis()-lastTopTransitionEnd<160L)return;
                float x=e.getX();if(x<gestureEdge||x>v.getWidth()-gestureEdge||!eligible(v))return;
                WebView.HitTestResult hit=v.getHitTestResult();
                if(hit!=null&&hit.getType()==WebView.HitTestResult.EDIT_TEXT_TYPE)return;
                owner=v;tracking=true;pointer=e.getPointerId(0);startX=e.getRawX();startY=e.getRawY();startScroll=v.getScrollY();return;
            case MotionEvent.ACTION_MOVE:
                if(!tracking||decided||owner!=v)return;
                // The full URL eligibility check still runs at both gesture boundaries.
                if(e.getPointerCount()!=1||e.getPointerId(0)!=pointer||!eligibleState(v)){resetGesture();return;}
                dx=e.getRawX()-startX;dy=e.getRawY()-startY;
                if(Math.abs(dx)>gestureHorizontal&&Math.abs(dx)>Math.abs(dy)*1.3f){resetGesture();return;}
                return;
            case MotionEvent.ACTION_UP:
                // Wait for the deliberate swipe to finish. Changing the
                // viewport while the finger is dragging causes visual jumps.
                if(tracking&&owner==v&&eligible(v)){
                    dx=e.getRawX()-startX;dy=e.getRawY()-startY;
                    decide(v.getScrollY());
                }
                resetGesture();return;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                resetGesture();return;
        }
    }
    private void decide(int y){
        int action=ChromeScrollPolicy.adaptiveDecision(hidden,dx,dy,y-startScroll,topSwipe,topScroll,nestedSwipe);
        if(action==ChromeScrollPolicy.NONE)return;
        decided=true;tracking=false;
        if(action==ChromeScrollPolicy.HIDE)hide();
        else showAnimated();
    }
    private void resetGesture(){tracking=decided=false;owner=null;pointer=-1;dx=dy=0;}
    private static float clamp(float x){return Math.max(0f,Math.min(1f,x));}
    private static void alpha(View v,float value){if(v.getAlpha()!=value)v.setAlpha(value);}
    private static void translationY(View v,float value){if(v.getTranslationY()!=value)v.setTranslationY(value);}
    private void render(float fraction){
        openness=clamp(fraction);
        // Animate a single top inset, not the entire page's translation.
        // The bottom edge and all lower chrome remain anchored throughout.
        updateContentInsets();
        translationY(top,-topHeight*(1f-openness));
        translationY(progress,-(topHeight+progressHeight)*(1f-openness));
        alpha(top,openness);
    }
    private void finish(boolean open){
        render(open?1f:0f);
        top.setVisibility(open?View.VISIBLE:View.INVISIBLE);
        hidden=!open;transitioning=false;
        lastTopTransitionEnd=android.os.SystemClock.uptimeMillis();
    }
    private void cancelMotion(){
        ++token;
        if(motion!=null){motion.cancel();motion=null;}
    }
    private void animateTo(boolean open){
        if(closed)return;
        float target=open?1f:0f;
        cancelMotion();hidden=!open;transitioning=true;
        // Start from the current visual state without a sudden viewport
        // resize. The inset follows the same easing as the upper toolbar.
        render(openness);
        top.setVisibility(View.VISIBLE);
        float distance=Math.abs(target-openness);
        if(distance<.001f){finish(open);return;}
        final int id=token;
        ValueAnimator anim=ValueAnimator.ofFloat(openness,target);motion=anim;
        anim.setDuration(Math.max(60L,Math.round((open?200f:180f)*distance)));
        anim.setInterpolator(easing);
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
        resetGesture();if(hidden||transitioning||openness<1f){cancelMotion();finish(true);}else updateContentInsets();syncLowerMode(false);
    }
    void close(){showImmediately();cancelLower();closed=true;cancelHandleIdle();}
}
