package io.hammerhall.springweb.core.sto;

/** Товара не хватает. {@code location} — где смотрели ({@code null} — по всей сети). */
public final class OutOfStock extends ShopRefusal {
    private final String sku;
    private final String location;
    private final int requested;
    private final int available;

    public OutOfStock(String sku, String location, int requested, int available) {
        super("не хватает товара " + sku + ": нужно " + requested + ", есть " + available);
        this.sku = sku; this.location = location; this.requested = requested; this.available = available;
    }

    public String sku() { return sku; }
    public String location() { return location; }
    public int requested() { return requested; }
    public int available() { return available; }
}
