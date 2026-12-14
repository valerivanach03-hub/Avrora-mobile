package com.avrora.mobile;

/** One decision per deliberate, vertical single-finger gesture. */
final class ChromeScrollPolicy {
    static final int NONE=0,HIDE=1,SHOW=2;
    static int decision(boolean hidden,float dx,float dy,int scrollDelta,int threshold,int scrollThreshold){
        if(Math.abs(dy)<threshold||Math.abs(dy)<Math.abs(dx)*1.5f)return NONE;
        if(hidden&&dy>0)return SHOW;
        if(!hidden&&dy<0&&scrollDelta>=scrollThreshold)return HIDE;
        return NONE;
    }
}
