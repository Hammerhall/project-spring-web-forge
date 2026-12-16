package io.hammerhall.springweb.core.auc;

public final class LotWithdrawn extends AuctionRefusal {
    private final int lot;
    public LotWithdrawn(int lot) { super("лот снят: " + lot); this.lot = lot; }
    public int lot() { return lot; }
}
