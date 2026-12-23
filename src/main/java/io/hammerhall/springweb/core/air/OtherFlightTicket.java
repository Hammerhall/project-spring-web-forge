package io.hammerhall.springweb.core.air;

/** Билет выписан не на этот рейс. {@code flight} — рейс, на который пришёл пассажир: {@code "SU1402"}. */
public final class OtherFlightTicket extends AirRefusal {
    private final String ticket;
    private final String flight;

    public OtherFlightTicket(String ticket, String flight) {
        super("билет " + ticket + " не на рейс " + flight);
        this.ticket = ticket;
        this.flight = flight;
    }

    public String ticket() { return ticket; }

    public String flight() { return flight; }
}
