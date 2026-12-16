package io.hammerhall.springweb.core.auc;

/** Счёта с таким номером нет. */
public final class InvoiceNotFound extends AuctionRefusal {
    private final long invoice;
    public InvoiceNotFound(long invoice) { super("счёт не найден: " + invoice); this.invoice = invoice; }
    public long invoice() { return invoice; }
}
