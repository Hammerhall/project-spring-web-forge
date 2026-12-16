package io.hammerhall.springweb.core.auc;

/** Комитента с таким номером нет. */
public final class ConsignorNotFound extends AuctionRefusal {
    private final long consignor;
    public ConsignorNotFound(long consignor) { super("комитент не найден: " + consignor); this.consignor = consignor; }
    public long consignor() { return consignor; }
}
