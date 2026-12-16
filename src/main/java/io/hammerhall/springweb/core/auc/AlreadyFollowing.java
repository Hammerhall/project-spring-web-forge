package io.hammerhall.springweb.core.auc;

/** Клиент уже следит за этим мастером. */
public final class AlreadyFollowing extends AuctionRefusal {
    private final long client;
    private final long maker;
    public AlreadyFollowing(long client, long maker) { super("клиент " + client + " уже следит за мастером " + maker); this.client = client; this.maker = maker; }
    public long client() { return client; }
    public long maker() { return maker; }
}
