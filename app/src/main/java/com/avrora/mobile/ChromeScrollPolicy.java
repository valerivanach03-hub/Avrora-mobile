package com.avrora.mobile;

/** One decision per deliberate, vertical single-finger gesture. */
final class ChromeScrollPolicy {
    static final int NONE=0,HIDE=1,SHOW=2;
    static boolean trackInputDismiss(boolean addressEditing,boolean keyboardVisible){return addressEditing||keyboardVisible;}
    static boolean keyboardDismissSwipe(float dx,float dy,int threshold){
        return threshold>0&&Math.abs(dy)>=threshold&&Math.abs(dy)>=Math.abs(dx)*1.5f;
    }
    static boolean hideLower(float dx,float dy,int threshold){return dy<=-threshold&&-dy>=Math.abs(dx)*1.6f;}
    static boolean rejectPull(float dx,float dy,int slop){
        return dy<-slop||Math.abs(dx)>slop&&Math.abs(dx)>Math.max(0,dy)*.65f;
    }
    static boolean startPull(float dx,float dy,int slop){
        return dy>slop&&dy>Math.abs(dx)*1.6f;
    }
    static boolean abortPull(float dx,float dy,int slop){
        return Math.abs(dx)>Math.max(slop,Math.max(0,dy)*.8f);
    }
    static int decision(boolean hidden,float dx,float dy,int scrollDelta,int threshold,int scrollThreshold){
        if(Math.abs(dy)<threshold||Math.abs(dy)<Math.abs(dx)*1.5f)return NONE;
        if(hidden&&dy>0)return SHOW;
        if(!hidden&&dy<0&&scrollDelta>=scrollThreshold)return HIDE;
        return NONE;
    }
    // A nested scroll container need not change WebView.getScrollY().
    // A longer, clearly vertical gesture is a conservative fallback.
    static int adaptiveDecision(boolean hidden,float dx,float dy,int scrollDelta,int threshold,int scrollThreshold,int nestedThreshold){
        int direct=decision(hidden,dx,dy,scrollDelta,threshold,scrollThreshold);
        if(direct!=NONE)return direct;
        if(!hidden&&dy<=-nestedThreshold&&-dy>=Math.abs(dx)*1.8f)return HIDE;
        return NONE;
    }
}
