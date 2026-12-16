package io.hammerhall.springweb.core.air;

/** Бронь в этом статусе не оплачивают: уже оплачена, отменена или снята. */
public final class BookingNotPayable extends AirRefusal {
    private final String pnr;
    private final BookingStatus status;

    public BookingNotPayable(String pnr, BookingStatus status) { super("бронь " + pnr + " нельзя оплатить в статусе " + status); this.pnr = pnr; this.status = status; }

    public String pnr() { return pnr; }
    public BookingStatus status() { return status; }
}
