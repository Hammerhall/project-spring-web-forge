package io.hammerhall.springweb.core.air;

/** Рейс снят из расписания: его больше нет и не будет. */
public final class FlightRemoved extends AirRefusal {
    private final long flight;

    public FlightRemoved(long flight) { super("рейс снят из расписания: " + flight); this.flight = flight; }

    public long flight() { return flight; }
}
