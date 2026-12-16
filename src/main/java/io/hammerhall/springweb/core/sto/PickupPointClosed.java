package io.hammerhall.springweb.core.sto;

/** Пункт выдачи закрыт. */
public final class PickupPointClosed extends ShopRefusal {
    private final String point;

    public PickupPointClosed(String point) {
        super("пункт выдачи закрыт: " + point);
        this.point = point;
    }

    public String point() { return point; }
}
