package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;

/**
 * Хранилище заявок для проверки: одно на заявки, сообщения, журнал событий и исходящие. Проверка создаёт его и кладёт
 * в контекст те службы, что нужны, — {@link #tickets()}, {@link #messages()}, {@link #journal()}, {@link #outbox()};
 * от одной службы к другой пути нет.
 */
public final class TicketDesk {

    private final Tickets tickets;
    private final Messages messages;
    private final TicketJournal journal;
    private final Outbox outbox;

    public TicketDesk(CallLog log, SupportClock clock) {
        TicketStore store = new TicketStore(clock);
        this.tickets = new Tickets(log, store);
        this.messages = new Messages(log, store);
        this.journal = new TicketJournal(log, store);
        this.outbox = new Outbox(log, store);
    }

    public Tickets tickets() { return tickets; }

    public Messages messages() { return messages; }

    public TicketJournal journal() { return journal; }

    public Outbox outbox() { return outbox; }
}
