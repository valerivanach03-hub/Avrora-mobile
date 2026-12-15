package com.avrora.mobile;

/** One transient throughput sample per running download. Uses monotonic milliseconds. */
final class DownloadRate {
    private long bytes=-1,time=-1;
    private double average;
    long sample(long count,long now){
        if(count<0||now<0){reset();return 0;}
        if(bytes<0||now<time||count<bytes||now-time>10000){
            bytes=count;time=now;average=0;return 0;
        }
        long elapsed=now-time;
        if(elapsed<500)return Math.round(average);
        long delta=count-bytes;bytes=count;time=now;
        if(delta==0){average=0;return 0;}
        double measured=delta*1000.0/elapsed;
        average=average>0?average*0.65+measured*0.35:measured;
        return Math.round(average);
    }
    void reset(){bytes=-1;time=-1;average=0;}
    static long remainingSeconds(long bytes,long total,long rate){
        if(bytes<0||total<=0||rate<=0||bytes>=total)return -1;
        long remaining=total-bytes;
        return remaining/rate+(remaining%rate==0?0:1);
    }
    static String duration(long seconds){
        if(seconds<0)return "";
        if(seconds>=86400)return "более суток";
        if(seconds>=3600)return (seconds/3600)+" ч "+((seconds%3600)/60)+" мин";
        if(seconds>=60)return (seconds/60)+" мин "+(seconds%60)+" с";
        return seconds+" с";
    }
}
