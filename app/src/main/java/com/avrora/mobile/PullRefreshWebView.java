package com.avrora.mobile;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Refresh the current page only after a deliberate single-finger downward pull
 * starting at the top of the WebView. Never intercept system edge navigation. */
final class PullRefreshWebView extends WebView {
    private final MainActivity a;
    private final KeyboardSwipe keyboardSwipe;
    private final int slop, threshold, edge, indicatorTravel;
    private float startX,startY;
    private int pointer=-1;
    private long gestureGeneration=-1L;
    private boolean candidate,dragging,aborted,armed;
    private TextView indicator;
    private String checkedUrl;
    private boolean checkedUrlAllowed;

    PullRefreshWebView(MainActivity activity){
        super(activity);a=activity;keyboardSwipe=new KeyboardSwipe(activity);
        slop=Math.max(ViewConfiguration.get(activity).getScaledTouchSlop(),a.dp(12));
        threshold=a.dp(88);
        edge=a.dp(24);
        indicatorTravel=a.dp(32);
    }

    private boolean eligibleState(){
        return !a.destroying&&!a.stopped&&a.active==this&&a.current!=null
            &&a.current.web==this&&!a.current.showingHome&&!a.current.homeRequested&&!a.current.rendererLost
            &&a.current.securityError.isEmpty()&&getScrollY()<=0;
    }

    private boolean sameGesture(){
        return eligibleState()&&a.current.navigationGeneration==gestureGeneration;
    }

    private boolean eligible(){
        if(!eligibleState()||getProgress()!=100||canScrollVertically(-1))return false;
        String url=getUrl();
        if(url==null)return false;
        if(!url.equals(checkedUrl)){
            checkedUrlAllowed=a.secureUrl(url)&&!ShieldRules.verificationPage(url);
            checkedUrl=url;
        }
        return checkedUrlAllowed;
    }

    private void updateIndicator(float distance){
        boolean ready=distance>=threshold;
        if(indicator==null){
            ViewParent parent=getParent();
            if(!(parent instanceof FrameLayout))return;
            FrameLayout frame=(FrameLayout)parent;
            TextView t=a.label("",13,a.teal);
            t.setGravity(Gravity.CENTER);
            t.setPadding(a.dp(16),a.dp(9),a.dp(16),a.dp(9));
            GradientDrawable bg=a.rounded(a.amoled()?0xf2080d0f:0xf214212b,22);
            bg.setStroke(a.dp(1),a.line);t.setBackground(bg);
            t.setElevation(a.dp(5));t.setClickable(false);t.setFocusable(false);
            t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            lp.topMargin=a.dp(10);frame.addView(t,lp);indicator=t;
        }
        String text=ready?"↻  Отпустите для обновления":"↓  Потяните для обновления";
        if(!text.contentEquals(indicator.getText()))indicator.setText(text);
        float translation=Math.min(indicatorTravel,Math.max(0,distance*.25f));
        if(indicator.getTranslationY()!=translation)indicator.setTranslationY(translation);
        armed=ready;
    }

    private void hideIndicator(){
        if(indicator!=null){
            ViewParent parent=indicator.getParent();
            if(parent instanceof FrameLayout)((FrameLayout)parent).removeView(indicator);
            indicator=null;
        }
    }

    private void reset(){
        hideIndicator();candidate=dragging=aborted=armed=false;pointer=-1;gestureGeneration=-1L;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(a.active==this){if(event.getActionMasked()==MotionEvent.ACTION_DOWN)a.cancelPendingViewport(this);keyboardSwipe.observe(this,a.address,event);}
        if(a.dynamicChrome!=null)a.dynamicChrome.touch(this,event);
        return super.dispatchTouchEvent(event);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        final int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            reset();startX=event.getX();startY=event.getY();pointer=event.getPointerId(0);
            candidate=!keyboardSwipe.startedWithInput()&&startX>edge&&startX<getWidth()-edge
                &&(a.dynamicChrome==null||a.dynamicChrome.allowsPullRefresh())&&eligible();
            if(candidate)gestureGeneration=a.current.navigationGeneration;
            boolean handled=super.onTouchEvent(event);
            if(candidate){
                WebView.HitTestResult hit=getHitTestResult();
                if(hit!=null&&hit.getType()==WebView.HitTestResult.EDIT_TEXT_TYPE)candidate=false;
            }
            return handled;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){
            candidate=false;
            if(dragging){aborted=true;armed=false;hideIndicator();return true;}
            return super.onTouchEvent(event);
        }
        if(action==MotionEvent.ACTION_MOVE&&(candidate||dragging)){
            int index=event.findPointerIndex(pointer);
            if(index<0){candidate=false;if(dragging){aborted=true;armed=false;hideIndicator();return true;}return super.onTouchEvent(event);}
            float dx=event.getX(index)-startX,dy=event.getY(index)-startY;
            if(!dragging){
                // Reject normal scrolling and horizontal gestures before
                // querying the WebView's URL, load state or scroll capability.
                if(event.getPointerCount()!=1||ChromeScrollPolicy.rejectPull(dx,dy,slop)||!sameGesture()){
                    candidate=false;
                }else if(ChromeScrollPolicy.startPull(dx,dy,slop)){
                    if(!eligible()||(a.dynamicChrome!=null&&!a.dynamicChrome.allowsPullRefresh())){
                        candidate=false;return super.onTouchEvent(event);
                    }
                    MotionEvent cancel=MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try{super.onTouchEvent(cancel);}finally{cancel.recycle();}
                    dragging=true;candidate=false;
                }
            }
            if(dragging){
                // The full engine eligibility check runs at gesture start and
                // release. During a consumed pull, verify only local state.
                if(!aborted&&(event.getPointerCount()!=1||ChromeScrollPolicy.abortPull(dx,dy,slop)||!sameGesture())){aborted=true;armed=false;hideIndicator();}
                if(!aborted)updateIndicator(Math.max(0,dy));
                return true;
            }
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            boolean consumed=dragging;
            boolean refresh=action==MotionEvent.ACTION_UP&&dragging&&!aborted&&armed&&sameGesture()&&eligible()
                &&event.getY()-startY>=threshold;
            reset();
            if(consumed){
                if(refresh)reload();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }
    @Override protected void onDetachedFromWindow(){
        // The parent may be in removeAllViews(); avoid mutating its child list reentrantly.
        TextView old=indicator;indicator=null;
        if(old!=null){old.setVisibility(GONE);ViewParent parent=old.getParent();if(parent instanceof FrameLayout){FrameLayout f=(FrameLayout)parent;f.post(()->{if(old.getParent()==f)f.removeView(old);});}}
        candidate=dragging=aborted=armed=false;pointer=-1;gestureGeneration=-1L;
        super.onDetachedFromWindow();
    }
}
