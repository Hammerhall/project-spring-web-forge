package io.hammerhall.springweb.core.auc;

/** Лота нет в листе наблюдения клиента. */
public final class NotWatching extends AuctionRefusal {
    private final long client;
    private final int lot;
    public NotWatching(long client, int lot) { super("клиент " + client + " не наблюдает лот " + lot); this.client = client; this.lot = lot; }
    public long client() { return client; }
    public int lot() { return lot; }
}
