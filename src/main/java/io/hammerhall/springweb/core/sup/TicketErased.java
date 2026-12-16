package io.hammerhall.springweb.core.sup;

/** Заявка стёрта по просьбе клиента: от неё остался только номер. */
public final class TicketErased extends SupportRefusal {
    private final long ticket;

    public TicketErased(long ticket) {
        super("заявка стёрта: " + ticket);
        this.ticket = ticket;
    }

    public long ticket() { return ticket; }
}
