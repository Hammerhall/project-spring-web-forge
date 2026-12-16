package io.hammerhall.springweb.core.auc;

/** Клиент не следит за этим мастером. */
public final class NotFollowing extends AuctionRefusal {
    private final long client;
    private final long maker;
    public NotFollowing(long client, long maker) { super("клиент " + client + " не следит за мастером " + maker); this.client = client; this.maker = maker; }
    public long client() { return client; }
    public long maker() { return maker; }
}
