package io.hammerhall.springweb.core.air;

/** Билета нет в листе ожидания рейса. */
public final class NotOnStandby extends AirRefusal {
    private final long flight;
    private final String ticket;

    public NotOnStandby(long flight, String ticket) { super("билета " + ticket + " нет в листе ожидания рейса " + flight); this.flight = flight; this.ticket = ticket; }

    public long flight() { return flight; }
    public String ticket() { return ticket; }
}
