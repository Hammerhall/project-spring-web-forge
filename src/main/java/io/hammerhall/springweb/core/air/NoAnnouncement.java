package io.hammerhall.springweb.core.air;

/** На этом языке объявления рейса нет: аэропорт вылета так не объявляет. */
public final class NoAnnouncement extends AirRefusal {
    private final String flight;
    private final String language;

    public NoAnnouncement(String flight, String language) { super("у рейса " + flight + " нет объявления на языке " + language); this.flight = flight; this.language = language; }

    public String flight() { return flight; }
    public String language() { return language; }
}
