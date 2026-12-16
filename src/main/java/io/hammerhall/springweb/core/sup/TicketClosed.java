package io.hammerhall.springweb.core.sup;

/** Заявка закрыта: в неё не пишут, к ней не применяют макросы, в неё не сливают. */
public final class TicketClosed extends SupportRefusal {
    private final long ticket;

    public TicketClosed(long ticket) {
        super("заявка закрыта: " + ticket);
        this.ticket = ticket;
    }

    public long ticket() { return ticket; }
}
