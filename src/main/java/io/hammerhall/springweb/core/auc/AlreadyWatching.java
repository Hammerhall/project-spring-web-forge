package io.hammerhall.springweb.core.auc;

/** Лот уже в листе наблюдения клиента. */
public final class AlreadyWatching extends AuctionRefusal {
    private final long client;
    private final int lot;
    public AlreadyWatching(long client, int lot) { super("клиент " + client + " уже наблюдает лот " + lot); this.client = client; this.lot = lot; }
    public long client() { return client; }
    public int lot() { return lot; }
}
