package io.hammerhall.springweb.core.auc;

/** Счёт аннулирован. */
public final class InvoiceCancelled extends AuctionRefusal {
    private final long invoice;
    public InvoiceCancelled(long invoice) { super("счёт аннулирован: " + invoice); this.invoice = invoice; }
    public long invoice() { return invoice; }
}
