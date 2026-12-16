package io.hammerhall.springweb.core;

import java.time.Instant;

/** Часы дома. В проверке — заданное время. */
public interface AuctionClock {
    Instant now();

    static AuctionClock fixed(Instant at) { return () -> at; }
}
