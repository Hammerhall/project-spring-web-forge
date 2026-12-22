package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.function.Consumer;

/**
 * Изменения заявок одного бренда — выборка из журнала событий: те же события {@link TicketEvent}, с теми же сквозными
 * номерами {@code seq}, но только по заявкам этого бренда. Хранилище общее с заявками ({@link Tickets}).
 *
 * <p>Чтение не мгновенное: {@link #after} возвращает то, что было в журнале в миг чтения; пока ответ идёт к тому, кто
 * спросил, заявки меняются дальше. Событие стёртой целиком заявки ни к какому бренду уже не относится — сюда оно не
 * попадает.
 */
public final class BrandChanges {

    private final CallLog log;
    private final TicketStore store;
    private volatile Gate readGate = Gate.open();

    public BrandChanges(CallLog log, Tickets tickets) { this.log = log; this.store = tickets.store(); }

    /** Для проверки: задержка чтения {@link #after} — журнал уже прочитан, ответ ещё не отдан. */
    public BrandChanges readGate(Gate gate) { readGate = gate; return this; }

    /** До {@code limit} событий заявок бренда с номером больше {@code afterSeq}, по номеру. */
    public List<TicketEvent> after(String brand, long afterSeq, int limit) {
        log.add("brand-changes " + brand + " " + afterSeq + " " + limit);
        List<TicketEvent> read = store.events(e -> ofBrand(e, brand), afterSeq, limit);
        readGate.pass();
        return read;
    }

    /**
     * Подписка на новые события заявок бренда: слушатель получает событие после того, как изменение записано, по
     * порядку номеров, в потоке того, кто менял заявку. Упавший слушатель другим не мешает.
     */
    public Subscription subscribe(String brand, Consumer<TicketEvent> listener) {
        log.add("subscribe-brand " + brand);
        return store.eventListeners.add(e -> {
            if (ofBrand(e, brand)) listener.accept(e);
        });
    }

    /** Для проверки: сколько подписок на события журнала открыто — и здесь, и в {@link TicketJournal}: журнал один. */
    public int subscribers() { return store.eventListeners.size(); }

    private boolean ofBrand(TicketEvent event, String brand) {
        try {
            return store.ticket(event.ticket()).brand().equals(brand);
        } catch (TicketNotFound | TicketErased e) {
            return false;
        }
    }
}
