package io.hammerhall.springweb.core.auc;

/** Торгов с таким кодом в доме нет. */
public final class SaleNotFound extends AuctionRefusal {
    private final String sale;
    public SaleNotFound(String sale) { super("торги не найдены: " + sale); this.sale = sale; }
    public String sale() { return sale; }
}
