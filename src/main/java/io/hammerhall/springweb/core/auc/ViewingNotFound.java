package io.hammerhall.springweb.core.auc;

/** Записи клиента на частный показ лота нет. */
public final class ViewingNotFound extends AuctionRefusal {
    private final int lot;
    private final long client;
    public ViewingNotFound(int lot, long client) { super("нет записи на показ: лот " + lot + ", клиент " + client); this.lot = lot; this.client = client; }
    public int lot() { return lot; }
    public long client() { return client; }
}
