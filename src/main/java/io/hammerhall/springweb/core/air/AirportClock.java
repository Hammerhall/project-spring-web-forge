package io.hammerhall.springweb.core.air;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Часы ядра: обычные {@link Clock} — {@code Instant.now(clock)}, {@code clock.instant()}, — только время в них
 * двигает проверка ({@link #set}, {@link #advance}). Пояс часов — UTC; местное время аэропорта — по поясу самого
 * аэропорта ({@link Airport#zone()}).
 *
 * <p>Каждый шаг часов — тик: подписчики {@link #onTick} узнают новое время в потоке того, кто подвинул часы. Так
 * служба замечает, что время прошло, даже если больше ничего не случилось.
 */
public final class AirportClock extends Clock {

    private final AtomicReference<Instant> now;
    private final ZoneId zone;
    private final Listeners<Instant> ticks;

    private AirportClock(AtomicReference<Instant> now, ZoneId zone, Listeners<Instant> ticks) {
        this.now = now; this.zone = zone; this.ticks = ticks;
    }

    /** Часы, стоящие на {@code start}. */
    public static AirportClock at(Instant start) {
        if (start == null) throw new IllegalArgumentException("время не задано");
        return new AirportClock(new AtomicReference<>(start), ZoneOffset.UTC, new Listeners<>());
    }

    /** Часы на моменте ISO-8601: {@code "2026-12-16T05:40:00Z"}. */
    public static AirportClock at(String instant) { return at(Instant.parse(instant)); }

    @Override public Instant instant() { return now.get(); }

    @Override public ZoneId getZone() { return zone; }

    /** Те же часы в другом поясе: время и тики общие. */
    @Override public Clock withZone(ZoneId other) {
        return zone.equals(other) ? this : new AirportClock(now, other, ticks);
    }

    /** Для проверки: поставить часы на {@code at} и разослать тик. */
    public void set(Instant at) {
        if (at == null) throw new IllegalArgumentException("время не задано");
        now.set(at);
        ticks.send(at);
    }

    /** Для проверки: подвинуть часы на {@code step} и разослать тик. */
    public void advance(Duration step) {
        ticks.send(now.updateAndGet(at -> at.plus(step)));
    }

    /** Подписка на тики: слушатель получает новое время после каждого шага часов. */
    public Subscription onTick(Consumer<Instant> listener) { return ticks.add(listener); }

    /** Сколько подписок на тики открыто сейчас. */
    public int tickListeners() { return ticks.size(); }
}
