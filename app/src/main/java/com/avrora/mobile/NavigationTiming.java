package com.avrora.mobile;

/** Local, best-effort command timing. Never logs or persists addresses. */
final class NavigationTiming {
    private static final long MAX_PENDING_MS=30000L;
    private String pendingUrl;
    private long commandAt=-1L,dispatchedAt=-1L,dispatchMs=-1L,startMs=-1L;
    void reset(){pendingUrl=null;commandAt=dispatchedAt=dispatchMs=startMs=-1L;}
    void dispatch(String url,long command,long sent){
        reset();
        if(url==null||url.isEmpty()||command<0||sent<command)return;
        pendingUrl=url;commandAt=command;dispatchedAt=sent;dispatchMs=sent-command;
    }
    void started(String url,long now){
        // Redirects, page links and late callbacks cannot reliably be assigned
        // to an earlier direct navigation. Do not reuse stale measurements.
        if(pendingUrl==null||!pendingUrl.equals(url)||now<dispatchedAt||now-dispatchedAt>MAX_PENDING_MS){
            reset();return;
        }
        startMs=now-commandAt;
        pendingUrl=null;commandAt=dispatchedAt=-1L;
    }
    long dispatchMs(){return dispatchMs;}
    long startMs(){return startMs;}
}
