package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Предзаказы новинок: очередь покупателей на партию, события очереди и подписка на них. */
public final class Preorders {

    /** Состояние предзаказа: ждёт, выкуплен, покупатель отказался, партия кончилась. */
    public enum State { WAITING, BOUGHT, REFUSED, SOLD_OUT }

    /** Что случилось: сдвинулось место в очереди, поступила партия, выкуп, отказ, партия кончилась. */
    public enum EventType { POSITION, ARRIVAL, BOUGHT, REFUSED, SOLD_OUT }

    /** Предзаказ: номер, товар, покупатель, состояние, место в очереди, {@code version}. */
    public record Preorder(long id, String sku, long customer, State state, int position, long version) {}

    /** Событие предзаказа: номер (с единицы, у каждого предзаказа свои), предзаказ, что случилось, место в очереди, когда. */
    public record PreorderEvent(long seq, long preorder, EventType type, int position, Instant at) {}

    /** Слушатель событий предзаказа. */
    public interface Listener { void onEvent(PreorderEvent event); }

    private final Map<Long, Preorder> preorders = new ConcurrentHashMap<>();
    private final Map<Long, Long> seqs = new ConcurrentHashMap<>();
    private final Listeners<Listener> listeners = new Listeners<>();
    private final CallLog log;
    private final Clock clock;

    public Preorders(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить предзаказ как есть. */
    public Preorders put(Preorder p) { preorders.put(p.id(), p); return this; }

    /**
     * Для проверки: событие — меняет предзаказ (место; выкуп, отказ, конец партии — состояние) и уходит подписчикам
     * сразу, в этом же потоке.
     */
    public PreorderEvent publish(long id, EventType type, int position) {
        PreorderEvent e;
        synchronized (this) {
            Preorder p = preorder0(id);
            State state = switch (type) {
                case BOUGHT -> State.BOUGHT;
                case REFUSED -> State.REFUSED;
                case SOLD_OUT -> State.SOLD_OUT;
                case POSITION, ARRIVAL -> p.state();
            };
            preorders.put(id, new Preorder(p.id(), p.sku(), p.customer(), state, position, p.version() + 1));
            e = new PreorderEvent(seqs.merge(id, 1L, Long::sum), id, type, position, clock.instant());
        }
        listeners.each(id, l -> l.onEvent(e));
        return e;
    }

    /** Для проверки: сколько подписок на предзаказ сейчас держит ядро. */
    public int subscribers(long id) { return listeners.count(id); }

    /** Предзаказ сейчас; нет — {@link NotFound} {@code PREORDER}. Журнал: {@code preorder 31}. */
    public Preorder preorder(long id) {
        log.add("preorder " + id);
        return preorder0(id);
    }

    /**
     * Подписаться на новые события предзаказа — в любом состоянии предзаказа. Упавший слушатель подписку не снимает.
     * Нет предзаказа — {@link NotFound} {@code PREORDER}. Журнал: {@code preorder-subscribe 31}, снятие —
     * {@code preorder-cancel 31}.
     */
    public Subscription subscribe(long id, Listener listener) {
        log.add("preorder-subscribe " + id);
        preorder0(id);
        return listeners.add(id, listener, () -> log.add("preorder-cancel " + id));
    }

    private Preorder preorder0(long id) {
        Preorder p = preorders.get(id);
        if (p == null) throw new NotFound(NotFound.Kind.PREORDER, id);
        return p;
    }
}
