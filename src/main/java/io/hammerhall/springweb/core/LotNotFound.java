package io.hammerhall.springweb.core;

public final class LotNotFound extends AuctionRefusal {
    private final int lot;
    public LotNotFound(int lot) { super("лот не найден: " + lot); this.lot = lot; }
    public int lot() { return lot; }
}
