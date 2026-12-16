package io.hammerhall.springweb.core.auc;

/** Заочного поручения с таким номером нет. */
public final class AbsenteeBidNotFound extends AuctionRefusal {
    private final long bid;
    public AbsenteeBidNotFound(long bid) { super("поручение не найдено: " + bid); this.bid = bid; }
    public long bid() { return bid; }
}
