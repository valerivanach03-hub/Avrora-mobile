package com.avrora.mobile;

/** Explicitly opted-in categories for cleanup at confirmed browser exit. */
final class AutoCleanPolicy {
    static final int JOURNAL=1, CACHE=2, COOKIES=4, STORAGE=8, BACK=16, ALL=31;
    private AutoCleanPolicy(){}
    static int sanitize(int value){return value&ALL;}
    static boolean selected(int mask,int feature){return (sanitize(mask)&feature)!=0;}
    static int changed(int mask,int feature,boolean on){
        if(feature!=JOURNAL&&feature!=CACHE&&feature!=COOKIES&&feature!=STORAGE&&feature!=BACK)return sanitize(mask);
        return sanitize(on?mask|feature:mask&~feature);
    }
    static int effective(boolean enabled,int mask){return enabled?sanitize(mask):0;}
}
