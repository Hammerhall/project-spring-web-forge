package io.hammerhall.springweb.core.sup;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * Часы, которые переводит проверка: {@link #set} и {@link #advance}. После каждого перевода — слушателям
 * {@link #onTick} новое время, по порядку, в потоке того, кто перевёл часы.
 */
public final class ManualClock implements SupportClock {

    private final Object lock = new Object();
    private final Listeners<Instant> ticks = new Listeners<>();
    private Instant now;

    public ManualClock(Instant start) { this.now = start; }

    @Override public Instant now() { synchronized (lock) { return now; } }

    /** Поставить время. Назад тоже можно — часы проверки. */
    public ManualClock set(Instant at) {
        synchronized (lock) {
            now = at;
            ticks.enqueue(at);
        }
        ticks.drain();
        return this;
    }

    /** Перевести вперёд на {@code step}. */
    public ManualClock advance(Duration step) {
        Instant at;
        synchronized (lock) {
            at = now.plus(step);
            now = at;
            ticks.enqueue(at);
        }
        ticks.drain();
        return this;
    }

    @Override public Subscription onTick(Consumer<Instant> listener) { return ticks.add(listener); }

    /** Для проверки: сколько подписок на ход часов открыто. */
    public int tickListeners() { return ticks.size(); }
}
