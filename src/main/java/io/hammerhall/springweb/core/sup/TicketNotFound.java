package io.hammerhall.springweb.core.sup;

/** Заявки с таким номером не было. */
public final class TicketNotFound extends SupportRefusal {
    private final long ticket;

    public TicketNotFound(long ticket) {
        super("заявка не найдена: " + ticket);
        this.ticket = ticket;
    }

    public long ticket() { return ticket; }
}
