package io.hammerhall.springweb.core.air;

/** По предложению не осталось мест. */
public final class NoSeatsLeft extends AirRefusal {
    private final String offer;

    public NoSeatsLeft(String offer) { super("мест по предложению не осталось: " + offer); this.offer = offer; }

    public String offer() { return offer; }
}
