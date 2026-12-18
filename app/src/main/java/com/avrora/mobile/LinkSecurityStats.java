package com.avrora.mobile;

/** In-memory event counts only; never receives URLs, filenames or package names.
 * Private browsing does not write to the normal activity's instance. */
final class LinkSecurityStats {
    enum Event { DECEPTIVE_LINK, NESTED_LINK, REDIRECT_LIMIT, UNSUPPORTED_LINK, DOWNLOAD_BLOCK, DOWNLOAD_WARNING, FILE_OPEN_WARNING, APK_MATCH, APK_UNKNOWN, APK_BLOCK }
    private final long[] counts=new long[Event.values().length];
    synchronized void record(Event event){
        int i=event.ordinal();
        if(counts[i]<Long.MAX_VALUE)counts[i]++;
    }
    synchronized Snapshot snapshot(){return new Snapshot(counts.clone());}
    synchronized void reset(){java.util.Arrays.fill(counts,0L);}
    static final class Snapshot {
        private final long[] counts;
        private Snapshot(long[] counts){this.counts=counts;}
        long get(Event event){return counts[event.ordinal()];}
    }
}
