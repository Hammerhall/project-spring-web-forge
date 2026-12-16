package io.hammerhall.springweb.core.air;

/** Нет брони с таким кодом. */
public final class BookingNotFound extends AirRefusal {
    private final String pnr;

    public BookingNotFound(String pnr) { super("бронь не найдена: " + pnr); this.pnr = pnr; }

    public String pnr() { return pnr; }
}
