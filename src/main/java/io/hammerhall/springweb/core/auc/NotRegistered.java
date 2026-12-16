package io.hammerhall.springweb.core.auc;

public final class NotRegistered extends AuctionRefusal {
    private final String client;
    public NotRegistered(String client) { super("клиент не зарегистрирован: " + client); this.client = client; }
    public String client() { return client; }
}
