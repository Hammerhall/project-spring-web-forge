package io.hammerhall.springweb.core.sto;

/** Основной адрес не удаляется: сначала сделайте основным другой. */
public final class MainAddressRemoval extends ShopRefusal {
    private final long address;

    public MainAddressRemoval(long address) {
        super("основной адрес не удаляется: " + address);
        this.address = address;
    }

    public long address() { return address; }
}
