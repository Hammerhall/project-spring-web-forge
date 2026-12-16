package io.hammerhall.springweb.core.sto;

/** Покупатель уже отложил свою штуку. */
public final class AlreadyReserved extends ShopRefusal {
    private final long sale;
    private final long customer;

    public AlreadyReserved(long sale, long customer) {
        super("покупатель " + customer + " уже отложил товар распродажи " + sale);
        this.sale = sale; this.customer = customer;
    }

    public long sale() { return sale; }
    public long customer() { return customer; }
}
