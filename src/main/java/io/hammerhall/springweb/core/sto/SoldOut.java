package io.hammerhall.springweb.core.sto;

/** Всё распродано. */
public final class SoldOut extends ShopRefusal {
    private final long sale;

    public SoldOut(long sale) {
        super("распродано: " + sale);
        this.sale = sale;
    }

    public long sale() { return sale; }
}
