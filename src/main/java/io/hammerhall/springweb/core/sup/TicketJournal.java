package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.function.Consumer;

/**
 * Журнал событий заявок — только дописывается. Номера событий ({@code seq}) сквозные по всем заявкам и растут.
 * Хранилище общее с заявками (создаёт {@link TicketDesk}).
 */
public final class TicketJournal {

    private final CallLog log;
    private final TicketStore store;

    TicketJournal(CallLog log, TicketStore store) { this.log = log; this.store = store; }

    /** Для проверки: с какого номера считать события. */
    public TicketJournal startAt(long seq) { store.eventsFrom(seq); return this; }

    /** До {@code limit} событий всех заявок с номером больше {@code afterSeq}, по номеру. */
    public List<TicketEvent> after(long afterSeq, int limit) {
        log.add("events " + afterSeq + " " + limit);
        return store.events(e -> true, afterSeq, limit);
    }

    /** До {@code limit} событий одной заявки с номером больше {@code afterSeq}, по номеру. */
    public List<TicketEvent> ofTicket(long ticket, long afterSeq, int limit) {
        log.add("ticket-events " + ticket + " " + afterSeq + " " + limit);
        return store.events(e -> e.ticket() == ticket, afterSeq, limit);
    }

    /** Номер последнего события; событий нет — 0. Дёшево. */
    public long last() {
        log.add("events-last");
        return store.lastSeq();
    }

    /**
     * Подписка на новые события всех заявок: слушатель получает событие после того, как изменение записано, по
     * порядку номеров, в потоке того, кто менял заявку. Упавший слушатель другим не мешает.
     */
    public Subscription subscribe(Consumer<TicketEvent> listener) {
        log.add("subscribe-events");
        return store.eventListeners.add(listener);
    }

    /** Для проверки: сколько подписок на события открыто. */
    public int subscribers() { return store.eventListeners.size(); }
}
