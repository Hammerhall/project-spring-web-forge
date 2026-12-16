package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/** Ставки в зале: аукционист вводит номер таблички и сумму. */
public final class FloorBids {

    /** Принятая ставка. {@code clerk} — кто ввёл, служебное поле дома. */
    public record AcceptedBid(long id, int lot, int paddle, Money amount, Instant acceptedAt, String clerk) {}

    private final CallLog log;
    private final AuctionClock clock;
    private final AtomicLong ids;

    /** {@code firstId} — с какого номера ставки начинать (проверка задаёт своё). */
    public FloorBids(CallLog log, AuctionClock clock, long firstId) {
        this.log = log; this.clock = clock; this.ids = new AtomicLong(firstId);
    }

    public AcceptedBid accept(int lot, int paddle, Money amount) {
        log.add("accept " + lot + " " + paddle + " " + amount);
        return new AcceptedBid(ids.getAndAdd(7), lot, paddle, amount, clock.now(), "clerk-03");
    }
}
