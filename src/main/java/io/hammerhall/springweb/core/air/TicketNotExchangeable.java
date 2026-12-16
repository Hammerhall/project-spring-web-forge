package io.hammerhall.springweb.core.air;

/** Билет в этом статусе не меняют: аннулирован, использован или пассажир уже на борту. */
public final class TicketNotExchangeable extends AirRefusal {
    private final String number;
    private final TicketStatus status;

    public TicketNotExchangeable(String number, TicketStatus status) { super("билет " + number + " нельзя обменять в статусе " + status); this.number = number; this.status = status; }

    public String number() { return number; }
    public TicketStatus status() { return status; }
}
