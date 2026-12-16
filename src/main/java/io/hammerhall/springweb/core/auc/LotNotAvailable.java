package io.hammerhall.springweb.core.auc;

/** Лот в этом состоянии купить нельзя: после торгов продаётся только непроданный. */
public final class LotNotAvailable extends AuctionRefusal {
    private final int lot;
    private final LotState state;
    public LotNotAvailable(int lot, LotState state) { super("лот " + lot + " недоступен: " + state); this.lot = lot; this.state = state; }
    public int lot() { return lot; }
    public LotState state() { return state; }
}
