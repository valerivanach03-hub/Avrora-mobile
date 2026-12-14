package com.avrora.mobile;

import java.util.concurrent.atomic.AtomicLong;

/** Process-local aggregate counters; no addresses, payloads or network probes. */
final class NetworkDiagnostics {
    private final AtomicLong allowed=new AtomicLong(), blocked=new AtomicLong(), bypassed=new AtomicLong();
    void allowed(){allowed.incrementAndGet();}
    void blocked(){blocked.incrementAndGet();}
    void bypassed(){bypassed.incrementAndGet();}
    long blockedCount(){return blocked.get();}
    Snapshot snapshot(){return new Snapshot(allowed.get(),blocked.get(),bypassed.get());}
    static final class Snapshot {
        final long allowed,blocked,bypassed;
        Snapshot(long allowed,long blocked,long bypassed){this.allowed=allowed;this.blocked=blocked;this.bypassed=bypassed;}
        long checked(){return allowed+blocked;}
        long observed(){return checked()+bypassed;}
        double blockedPercent(){return checked()==0?Double.NaN:100d*blocked/checked();}
    }
}
