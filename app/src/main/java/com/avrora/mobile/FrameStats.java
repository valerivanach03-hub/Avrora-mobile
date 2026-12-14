package com.avrora.mobile;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.FrameMetrics;
import android.view.Window;
import java.util.Locale;

/** Local window frame timings, not video FPS. No polling or network traffic. */
final class FrameStats {
    private long frames,late,missedReports,maxNs;
    private double totalNs;
    private float refreshHz=60f;
    private Api24 collector;
    void start(Window window,float hz){
        if(!Float.isNaN(hz)&&!Float.isInfinite(hz)&&hz>0)refreshHz=hz;
        if(Build.VERSION.SDK_INT>=24&&collector==null){
            collector=new Api24(window,this);
        }
    }
    void stop(){
        if(collector!=null){collector.close();collector=null;}
    }
    private void sample(long duration,long deadline,int dropped){
        if(dropped>0)missedReports+=dropped;
        if(duration<0)return;
        long budget=deadline>0?deadline:Math.round(1000000000d/refreshHz);
        frames++;totalNs+=duration;maxNs=Math.max(maxNs,duration);
        if(duration>budget)late++;
    }
    String rate(){return String.format(Locale.US,"%.0f Гц",refreshHz);}
    String count(){return Build.VERSION.SDK_INT<24?"Недоступно":Long.toString(frames);}
    String average(){return frames==0?"—":String.format(Locale.US,"%.1f мс",totalNs/frames/1000000d);}
    String maximum(){return frames==0?"—":String.format(Locale.US,"%.1f мс",maxNs/1000000d);}
    String lateShare(){return frames==0?"—":String.format(Locale.US,"%.1f%%",100d*late/frames);}
    String dropped(){return Build.VERSION.SDK_INT<24?"—":Long.toString(missedReports);}
    private static final class Api24 implements Window.OnFrameMetricsAvailableListener {
        private final Window window;
        private final FrameStats stats;
        private boolean closed;
        Api24(Window w,FrameStats owner){
            window=w;stats=owner;
            w.addOnFrameMetricsAvailableListener(this,new Handler(Looper.getMainLooper()));
        }
        @Override public void onFrameMetricsAvailable(Window w,FrameMetrics metrics,int dropped){
            if(closed)return;
            long deadline=Build.VERSION.SDK_INT>=31?metrics.getMetric(FrameMetrics.DEADLINE):-1;
            stats.sample(metrics.getMetric(FrameMetrics.TOTAL_DURATION),deadline,dropped);
        }
        void close(){closed=true;window.removeOnFrameMetricsAvailableListener(this);}
    }
}
