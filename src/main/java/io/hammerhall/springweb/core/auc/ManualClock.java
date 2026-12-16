package io.hammerhall.springweb.core.auc;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Часы, которые двигает проверка. {@link #set} и {@link #advance} только переводят стрелки; такт для подписчиков
 * {@link #onTick} — отдельной командой {@link #tick()}. Слушатели зовутся в потоке того, кто дал такт.
 */
public final class ManualClock implements AuctionClock {

    private final AtomicReference<Instant> now;
    private final ZoneId zone;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public ManualClock(Instant start) { this(start, HOUSE_ZONE); }

    public ManualClock(Instant start, ZoneId zone) { this.now = new AtomicReference<>(start); this.zone = zone; }

    @Override public Instant now() { return now.get(); }

    @Override public ZoneId zone() { return zone; }

    /** Для проверки: поставить время. */
    public ManualClock set(Instant at) { now.set(at); return this; }

    /** Для проверки: сдвинуть время вперёд (или назад — отрицательным сроком). */
    public ManualClock advance(Duration by) { now.updateAndGet(t -> t.plus(by)); return this; }

    /** Для проверки: такт — позвать всех слушателей по очереди. */
    public ManualClock tick() {
        for (Runnable listener : listeners) listener.run();
        return this;
    }

    @Override
    public Subscription onTick(Runnable listener) {
        Runnable own = listener::run;   // своя обёртка: одна подписка — одна запись, даже для одного слушателя
        listeners.add(own);
        return () -> listeners.remove(own);
    }

    /** Для проверки: сколько подписок на такт открыто. */
    public int tickListeners() { return listeners.size(); }
}
