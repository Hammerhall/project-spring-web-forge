package io.hammerhall.springweb.core.air;

/** Регистрация на рейс закончилась. {@code flight} — номер рейса, как его искали: {@code "4012"}. */
public final class CheckInClosed extends AirRefusal {
    private final String flight;

    public CheckInClosed(String flight) { super("регистрация на рейс закончилась: " + flight); this.flight = flight; }

    public String flight() { return flight; }
}
