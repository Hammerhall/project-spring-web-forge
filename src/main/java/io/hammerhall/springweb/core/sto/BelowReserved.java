package io.hammerhall.springweb.core.sto;

/** Остаток не может стать меньше уже зарезервированного. */
public final class BelowReserved extends ShopRefusal {
    private final String location;
    private final String sku;
    private final int reserved;

    public BelowReserved(String location, String sku, int reserved) {
        super("на " + location + " под заказы зарезервировано " + reserved + " шт. " + sku);
        this.location = location; this.sku = sku; this.reserved = reserved;
    }

    public String location() { return location; }
    public String sku() { return sku; }
    public int reserved() { return reserved; }
}
