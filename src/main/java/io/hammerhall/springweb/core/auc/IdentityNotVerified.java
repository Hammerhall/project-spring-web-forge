package io.hammerhall.springweb.core.auc;

/** Личность клиента дом ещё не проверил: регистрироваться на торги ему рано. */
public final class IdentityNotVerified extends AuctionRefusal {
    private final long client;
    public IdentityNotVerified(long client) { super("личность не проверена: " + client); this.client = client; }
    public long client() { return client; }
}
