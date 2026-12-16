package io.hammerhall.springweb.core.air;

/** На рейсе за этим креслом пассажир не числится. */
public final class NoPassengerInSeat extends AirRefusal {
    private final long flight;
    private final String seat;

    public NoPassengerInSeat(long flight, String seat) { super("на рейсе " + flight + " в кресле " + seat + " пассажира нет"); this.flight = flight; this.seat = seat; }

    public long flight() { return flight; }
    public String seat() { return seat; }
}
