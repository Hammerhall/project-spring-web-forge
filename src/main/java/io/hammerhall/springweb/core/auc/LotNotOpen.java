package io.hammerhall.springweb.core.auc;

/** Лот сейчас не принимает ставок: не открыт в зале или уже закрыт. */
public final class LotNotOpen extends AuctionRefusal {
    private final String sale;
    private final int lot;
    public LotNotOpen(String sale, int lot) { super("лот " + lot + " не открыт для ставок на торгах " + sale); this.sale = sale; this.lot = lot; }
    public String sale() { return sale; }
    public int lot() { return lot; }
}
