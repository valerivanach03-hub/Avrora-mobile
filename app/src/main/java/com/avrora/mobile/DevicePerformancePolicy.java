package com.avrora.mobile;

/** Conservative resource budgets; no forced display mode or video-quality changes. */
final class DevicePerformancePolicy {
    static final int TRIM_MEMORY_RUNNING_LOW = 10;
    static final int TRIM_MEMORY_RUNNING_CRITICAL = 15;
    static final int TRIM_MEMORY_UI_HIDDEN = 20;
    static final int TRIM_MEMORY_BACKGROUND = 40;

    private DevicePerformancePolicy(){}
    static int baseTier(boolean lowRam,int heapMb,long totalRamBytes){
        long mib=totalRamBytes/1048576L;
        if(lowRam||(heapMb>0&&heapMb<=128)||(mib>0&&mib<=2048))return 0;
        if((heapMb>0&&heapMb<=192)||(mib>0&&mib<=3072))return 1;
        return 2;
    }
    static int effectiveTier(boolean eco,int base,int pressure){
        int normalTier=eco?Math.max(0,Math.min(2,base)):2;
        int pressureTier=Math.max(0,Math.min(2,pressure));
        return Math.max(0,normalTier-pressureTier);
    }
    static int previewLimit(int tier){return tier==0?4:tier==1?8:12;}
    static int previewWidth(int tier){return tier==0?160:tier==1?200:240;}
    // Do not render software snapshots on routine switches under memory
    // pressure. A user opening the tab picker may still request one.
    static boolean shouldCapturePreview(boolean explicit,boolean cached,boolean sameGeneration,long ageMs,int tier,int pressure){
        if(!explicit&&pressure>0)return false;
        long reuseMs=explicit?800L:tier<=0?2400L:tier==1?1600L:800L;
        return !cached||!sameGeneration||ageMs<0||ageMs>=reuseMs;
    }
    // Background navigation still persists; coalesce bursts rather than
    // dropping state or pausing website timers outside the user's Eco choice.
    static long sessionSaveDelay(boolean stopped){return stopped?1500L:250L;}
    static long viewportIdleDelay(boolean stopped){return stopped?3000L:900L;}
    static boolean shouldTrimHomes(int eligible,int tier){return eligible>(tier==0?0:1);}
    static boolean canReclaimBackground(boolean current,boolean hasWebView,
                                         boolean protectedWork,boolean loading,boolean critical){
        return !current&&hasWebView&&!protectedWork&&(critical||!loading);
    }
    static boolean shouldKeepMostRecentBackground(int effectiveTier,boolean critical){
        return !critical&&effectiveTier>0;
    }
    static boolean shouldTrimBackgroundWebViews(int trimLevel){
        return trimLevel==TRIM_MEMORY_RUNNING_LOW
            ||trimLevel==TRIM_MEMORY_RUNNING_CRITICAL
            ||trimLevel>=TRIM_MEMORY_BACKGROUND;
    }
    static long frameBudgetNs(float hz){
        if(Float.isNaN(hz)||Float.isInfinite(hz)||hz<=0)hz=60f;
        return Math.round(1000000000d/hz);
    }
}
