package io.hammerhall.springweb.core.sto;

/** Новая цена ниже закупочной. */
public final class BelowPurchasePrice extends ShopRefusal {
    private final String sku;
    private final String store;
    private final java.math.BigDecimal purchase;

    public BelowPurchasePrice(String sku, String store, java.math.BigDecimal purchase) {
        super("цена " + sku + " в магазине " + store + " не может быть ниже закупочной " + purchase);
        this.sku = sku; this.store = store; this.purchase = purchase;
    }

    public String sku() { return sku; }
    public String store() { return store; }
    public java.math.BigDecimal purchase() { return purchase; }
}
