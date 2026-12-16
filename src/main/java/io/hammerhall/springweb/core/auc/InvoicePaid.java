package io.hammerhall.springweb.core.auc;

/** Счёт уже оплачен: аннулировать или оплатить его ещё раз нельзя. */
public final class InvoicePaid extends AuctionRefusal {
    private final long invoice;
    public InvoicePaid(long invoice) { super("счёт уже оплачен: " + invoice); this.invoice = invoice; }
    public long invoice() { return invoice; }
}
