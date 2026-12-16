package io.hammerhall.springweb.core.air;

/** Рейс перенумерован: теперь он — рейс {@code newId}. */
public final class FlightRenumbered extends AirRefusal {
    private final long flight;
    private final long newId;

    public FlightRenumbered(long flight, long newId) { super("рейс " + flight + " теперь под номером " + newId); this.flight = flight; this.newId = newId; }

    public long flight() { return flight; }
    public long newId() { return newId; }
}
