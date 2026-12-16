package io.hammerhall.springweb.core.sto;

/** У клиента уже наибольшее число адресов. */
public final class AddressLimit extends ShopRefusal {
    private final int max;

    public AddressLimit(int max) {
        super("адресов не больше " + max);
        this.max = max;
    }

    public int max() { return max; }
}
