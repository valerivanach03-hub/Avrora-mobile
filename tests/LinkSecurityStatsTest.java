package com.avrora.mobile;

public final class LinkSecurityStatsTest {
    public static void main(String[] args)throws Exception{
        LinkSecurityStats stats=new LinkSecurityStats();
        for(LinkSecurityStats.Event event:LinkSecurityStats.Event.values()){
            if(stats.snapshot().get(event)!=0)throw new AssertionError("initial counter");
            stats.record(event);
        }
        LinkSecurityStats.Snapshot before=stats.snapshot();
        stats.record(LinkSecurityStats.Event.DECEPTIVE_LINK);
        if(before.get(LinkSecurityStats.Event.DECEPTIVE_LINK)!=1||
            stats.snapshot().get(LinkSecurityStats.Event.DECEPTIVE_LINK)!=2)throw new AssertionError("snapshot");
        Thread[] workers=new Thread[4];
        for(int i=0;i<workers.length;i++){
            workers[i]=new Thread(()->{for(int j=0;j<1000;j++)stats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);});
            workers[i].start();
        }
        for(Thread worker:workers)worker.join();
        if(stats.snapshot().get(LinkSecurityStats.Event.DOWNLOAD_BLOCK)!=4001)throw new AssertionError("concurrent count");
        LinkSecurityStats other=new LinkSecurityStats();
        if(other.snapshot().get(LinkSecurityStats.Event.DOWNLOAD_BLOCK)!=0)throw new AssertionError("instance isolation");
        stats.reset();
        for(LinkSecurityStats.Event event:LinkSecurityStats.Event.values()){
            if(stats.snapshot().get(event)!=0||before.get(event)!=1)throw new AssertionError("reset and snapshot isolation");
        }
        System.out.println("Link security statistics tests passed");
    }
}
