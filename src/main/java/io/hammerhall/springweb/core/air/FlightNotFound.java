package io.hammerhall.springweb.core.air;

/**
 * Рейса нет. {@code flight} — как его искали: номер рейса в ядре ({@code "4012"}) или код с датой
 * ({@code "SU 1402 2026-12-16"}).
 */
public final class FlightNotFound extends AirRefusal {
    private final String flight;

    public FlightNotFound(String flight) { super("рейс не найден: " + flight); this.flight = flight; }

    public FlightNotFound(long id) { this(String.valueOf(id)); }

    public String flight() { return flight; }
}
