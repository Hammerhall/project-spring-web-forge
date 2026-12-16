package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * События заказа для приложения: журнал (номера идут подряд, у каждого заказа свои) и подписка на новые события.
 * Кроме событий ядро шлёт подписчикам сигнал «связь жива» — сердцебиение.
 */
public final class OrderEvents {

    /** Событие заказа: номер в журнале заказа (с единицы), заказ, новый статус, когда, пояснение ({@code null} — нет). */
    public record OrderEvent(long seq, long order, OrderStatus status, Instant at, String note) {}

    /** Слушатель событий заказа. */
    public interface Listener {
        void onEvent(OrderEvent event);

        /** Сигнал «связь жива»; событий нет. */
        default void onHeartbeat() {}
    }

    private final Map<Long, List<OrderEvent>> journal = new ConcurrentHashMap<>();
    private final Map<Long, AtomicLong> seqs = new ConcurrentHashMap<>();
    private final Listeners<Listener> listeners = new Listeners<>();
    private final CallLog log;
    private final Clock clock;

    public OrderEvents(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: новое событие заказа — в журнал и подписчикам, сразу, в этом же потоке. */
    public OrderEvent publish(long order, OrderStatus status, String note) {
        OrderEvent e = new OrderEvent(seqs.computeIfAbsent(order, o -> new AtomicLong()).incrementAndGet(), order, status,
                clock.instant(), note);
        journal.computeIfAbsent(order, o -> new CopyOnWriteArrayList<>()).add(e);
        listeners.each(order, l -> l.onEvent(e));
        return e;
    }

    /** Для проверки: сердцебиение подписчикам заказа. */
    public void heartbeat(long order) { listeners.each(order, Listener::onHeartbeat); }

    /** Для проверки: сколько подписок на заказ сейчас держит ядро. */
    public int subscribers(long order) { return listeners.count(order); }

    /** Журнал событий заказа по порядку. Журнал обращений: {@code events 100001}. */
    public List<OrderEvent> history(long order) {
        log.add("events " + order);
        return List.copyOf(journal.getOrDefault(order, List.of()));
    }

    /**
     * Подписаться на новые события заказа (прошлых подписка не присылает). Ядро держит подписку, пока её не снимут;
     * упавший слушатель подписку не снимает. Журнал: {@code events-subscribe 100001}, снятие — {@code events-cancel 100001}.
     */
    public Subscription subscribe(long order, Listener listener) {
        log.add("events-subscribe " + order);
        return listeners.add(order, listener, () -> log.add("events-cancel " + order));
    }
}
