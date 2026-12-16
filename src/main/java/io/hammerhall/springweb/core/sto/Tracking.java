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
 * Отслеживание доставки заказа: журнал статусов перевозчика (номера подряд, у каждого заказа свои) и подписка на
 * новые. Статус — строкой перевозчика: {@code accepted}, {@code in_transit}, {@code courier}, {@code at_pickup},
 * {@code in_locker}, {@code slot_moved}, {@code delivered}, … — список растёт, ядро его не толкует. Кроме статусов
 * ядро шлёт подписчикам такт — повод посмотреть на часы.
 */
public final class Tracking {

    /**
     * Статус доставки: номер в журнале заказа (с единицы), заказ, статус, когда, где (пункт, город; {@code null} —
     * нет), до какого момента заказ хранится в пункте ({@code null} — не в пункте).
     */
    public record TrackingEvent(long seq, long order, String status, Instant at, String place, Instant keepUntil) {}

    /** Слушатель статусов доставки. */
    public interface Listener {
        void onEvent(TrackingEvent event);

        /** Такт: новых статусов нет, но время идёт. */
        default void onTick() {}
    }

    private final Map<Long, List<TrackingEvent>> journal = new ConcurrentHashMap<>();
    private final Map<Long, AtomicLong> seqs = new ConcurrentHashMap<>();
    private final Listeners<Listener> listeners = new Listeners<>();
    private final CallLog log;
    private final Clock clock;

    public Tracking(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: новый статус — в журнал и подписчикам, сразу, в этом же потоке. */
    public TrackingEvent publish(long order, String status, String place, Instant keepUntil) {
        TrackingEvent e = new TrackingEvent(seqs.computeIfAbsent(order, o -> new AtomicLong()).incrementAndGet(), order,
                status, clock.instant(), place, keepUntil);
        journal.computeIfAbsent(order, o -> new CopyOnWriteArrayList<>()).add(e);
        listeners.each(order, l -> l.onEvent(e));
        return e;
    }

    /** Для проверки: такт подписчикам заказа. */
    public void tick(long order) { listeners.each(order, Listener::onTick); }

    /** Для проверки: сколько подписок на заказ сейчас держит ядро. */
    public int subscribers(long order) { return listeners.count(order); }

    /** Статусы заказа с номером больше {@code afterSeq} ({@code 0} — все), по порядку. Журнал: {@code tracking 100001 3}. */
    public List<TrackingEvent> since(long order, long afterSeq) {
        log.add("tracking " + order + " " + afterSeq);
        return journal.getOrDefault(order, List.of()).stream().filter(e -> e.seq() > afterSeq).toList();
    }

    /**
     * Подписаться на новые статусы заказа (прошлых подписка не присылает). Упавший слушатель подписку не снимает.
     * Журнал: {@code tracking-subscribe 100001}, снятие — {@code tracking-cancel 100001}.
     */
    public Subscription subscribe(long order, Listener listener) {
        log.add("tracking-subscribe " + order);
        return listeners.add(order, listener, () -> log.add("tracking-cancel " + order));
    }
}
