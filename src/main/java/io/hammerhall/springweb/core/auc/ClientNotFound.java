package io.hammerhall.springweb.core.auc;

/** Клиента с таким номером нет. */
public final class ClientNotFound extends AuctionRefusal {
    private final long client;
    public ClientNotFound(long client) { super("клиент не найден: " + client); this.client = client; }
    public long client() { return client; }
}
