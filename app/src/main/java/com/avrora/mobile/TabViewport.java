package com.avrora.mobile;

/** Safe, bounded scroll-position persistence for WebViews recreated after memory pressure. */
final class TabViewport {
    private static final int MAX_OFFSET = 5000000;

    private TabViewport(){}

    static int clamp(int offset){
        return Math.max(0,Math.min(MAX_OFFSET,offset));
    }

    /** WebView scroll offsets are device pixels; persist CSS pixels so density/zoom changes are safer. */
    static int cssOffset(int viewPixels,float scale){
        if(viewPixels<=0)return 0;
        float safeScale=(Float.isNaN(scale)||Float.isInfinite(scale)||scale<0.1f||scale>10f)?1f:scale;
        return clamp(Math.round(viewPixels/safeScale));
    }

    static boolean hasPosition(int x,int y){
        return clamp(x)>0||clamp(y)>0;
    }

    /** Clamp to the currently available document extent and retry after late layout changes. */
    static String restoreScript(int x,int y){
        int safeX=clamp(x),safeY=clamp(y);
        return "(function(){try{var x="+safeX+",y="+safeY+";var url=location.href,cancelled=false;function stop(){cancelled=true;cleanup();}function cleanup(){window.removeEventListener('pointerdown',stop,true);window.removeEventListener('touchstart',stop,true);window.removeEventListener('wheel',stop,true);window.removeEventListener('keydown',stop,true);}['pointerdown','touchstart','wheel','keydown'].forEach(function(e){window.addEventListener(e,stop,true);});function r(){if(cancelled||location.href!==url||document.visibilityState==='hidden')return;var d=document.documentElement,b=document.body;var w=Math.max(d?d.scrollWidth:0,b?b.scrollWidth:0),h=Math.max(d?d.scrollHeight:0,b?b.scrollHeight:0);window.scrollTo(Math.min(x,Math.max(0,w-window.innerWidth)),Math.min(y,Math.max(0,h-window.innerHeight)));}r();requestAnimationFrame(r);setTimeout(r,120);setTimeout(r,420);setTimeout(cleanup,500);return true;}catch(e){return false;}})();";
    }
}
