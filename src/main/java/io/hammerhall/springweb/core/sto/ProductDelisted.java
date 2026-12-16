package io.hammerhall.springweb.core.sto;

/** Товар снят с продажи: цены у него больше нет. */
public final class ProductDelisted extends ShopRefusal {
    private final String sku;

    public ProductDelisted(String sku) {
        super("товар снят с продажи: " + sku);
        this.sku = sku;
    }

    public String sku() { return sku; }
}
