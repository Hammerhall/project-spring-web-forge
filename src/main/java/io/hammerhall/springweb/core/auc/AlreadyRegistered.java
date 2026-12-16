package io.hammerhall.springweb.core.auc;

/** Клиент уже зарегистрирован на эти торги; {@code paddle} — выданный ему паддл. */
public final class AlreadyRegistered extends AuctionRefusal {
    private final String sale;
    private final long client;
    private final int paddle;
    public AlreadyRegistered(String sale, long client, int paddle) { super("клиент " + client + " уже зарегистрирован на " + sale + ", паддл " + paddle); this.sale = sale; this.client = client; this.paddle = paddle; }
    public String sale() { return sale; }
    public long client() { return client; }
    public int paddle() { return paddle; }
}
