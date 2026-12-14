package com.avrora.mobile;

/** Conservative resource budgets; no forced display mode or video-quality changes. */
final class DevicePerformancePolicy {
    private DevicePerformancePolicy(){}
    static int baseTier(boolean lowRam,int heapMb,long totalRamBytes){
        long mib=totalRamBytes/1048576L;
        if(lowRam||(heapMb>0&&heapMb<=128)||(mib>0&&mib<=2048))return 0;
        if((heapMb>0&&heapMb<=192)||(mib>0&&mib<=3072))return 1;
        return 2;
    }
    static int effectiveTier(boolean eco,int base,int pressure){
        return eco?Math.max(0,Math.min(2,base)-Math.max(0,Math.min(2,pressure))):2;
    }
    static int previewLimit(int tier){return tier==0?4:tier==1?8:12;}
    static int previewWidth(int tier){return tier==0?160:tier==1?200:240;}
    static boolean shouldTrimHomes(int eligible,int tier){return eligible>(tier==0?0:1);}
    static long frameBudgetNs(float hz){
        if(Float.isNaN(hz)||Float.isInfinite(hz)||hz<=0)hz=60f;
        return Math.round(1000000000d/hz);
    }
}
