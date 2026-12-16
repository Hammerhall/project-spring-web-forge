package io.hammerhall.springweb.core.auc;

import java.time.Instant;

/** Торги ещё не закончились: расчёта с комитентом пока нет. {@code closesAt} — когда закончатся. */
public final class SettlementNotReady extends AuctionRefusal {
    private final long consignor;
    private final String sale;
    private final Instant closesAt;
    public SettlementNotReady(long consignor, String sale, Instant closesAt) { super("расчёт не готов: торги " + sale + " идут до " + closesAt); this.consignor = consignor; this.sale = sale; this.closesAt = closesAt; }
    public long consignor() { return consignor; }
    public String sale() { return sale; }
    public Instant closesAt() { return closesAt; }
}
