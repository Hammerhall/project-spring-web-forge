package io.hammerhall.springweb.core.sto;

/** Курьер в этот город не возит. */
public final class NoDelivery extends ShopRefusal {
    private final String city;

    public NoDelivery(String city) {
        super("курьер не возит в город: " + city);
        this.city = city;
    }

    public String city() { return city; }
}
