package io.hammerhall.springweb.core.sto;

/** Предложение продавца снято с площадки: править его нельзя. */
public final class OfferWithdrawn extends ShopRefusal {
    private final long offer;

    public OfferWithdrawn(long offer) {
        super("предложение снято: " + offer);
        this.offer = offer;
    }

    public long offer() { return offer; }
}
