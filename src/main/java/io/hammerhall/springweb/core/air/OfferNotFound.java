package io.hammerhall.springweb.core.air;

/** Такого предложения этой брони не делали. */
public final class OfferNotFound extends AirRefusal {
    private final String offer;

    public OfferNotFound(String offer) { super("предложение не найдено: " + offer); this.offer = offer; }

    public String offer() { return offer; }
}
