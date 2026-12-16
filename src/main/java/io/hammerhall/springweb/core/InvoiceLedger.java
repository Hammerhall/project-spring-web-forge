package io.hammerhall.springweb.core;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/** Счета покупателям и их оплата. Каждый вызов {@link #pay} — настоящее списание. */
public final class InvoiceLedger {

    public record Payment(long id, long invoice, Money amount, String method, Instant at) {}

    /** Задержка списания: проверка решает, когда оно закончится. */
    public interface Gate { void pass(); }

    private final CallLog log;
    private final AuctionClock clock;
    private final Gate gate;
    private final AtomicLong ids = new AtomicLong(70_001);

    public InvoiceLedger(CallLog log, AuctionClock clock, Gate gate) {
        this.log = log; this.clock = clock; this.gate = gate;
    }

    public Payment pay(long invoice, Money amount, String method) {
        log.add("pay " + invoice + " " + amount + " " + method);
        gate.pass();
        return new Payment(ids.getAndIncrement(), invoice, amount, method, clock.now());
    }
}
