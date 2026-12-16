package io.hammerhall.springweb.core.air;

/** В стране нет представительства авиакомпании. */
public final class MarketNotFound extends AirRefusal {
    private final String country;

    public MarketNotFound(String country) { super("нет представительства в стране: " + country); this.country = country; }

    public String country() { return country; }
}
