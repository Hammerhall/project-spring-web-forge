package io.hammerhall.springweb.core.sto;

/** Цена товара изменилась с тех пор, как его положили в корзину. */
public final class PriceChanged extends ShopRefusal {
    private final String sku;
    private final java.math.BigDecimal was;
    private final java.math.BigDecimal now;

    public PriceChanged(String sku, java.math.BigDecimal was, java.math.BigDecimal now) {
        super("цена " + sku + " изменилась: была " + was + ", стала " + now);
        this.sku = sku; this.was = was; this.now = now;
    }

    public String sku() { return sku; }
    public java.math.BigDecimal was() { return was; }
    public java.math.BigDecimal now() { return now; }
}
