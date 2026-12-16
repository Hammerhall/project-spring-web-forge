package io.hammerhall.springweb.core.sto;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Часы, которые двигает проверка: стоят, пока их не переставят ({@link #set}) или не подвинут ({@link #advance});
 * с {@link #stepEveryRead} сами уходят вперёд на шаг после каждого чтения. Пояс — UTC, если не задан другой;
 * {@link #withZone} даёт те же часы в другом поясе (время у них общее).
 */
public final class MovableClock extends Clock {
    private final AtomicReference<Instant> now;
    private final AtomicReference<Duration> step;
    private final ZoneId zone;

    public MovableClock(Instant start) { this(new AtomicReference<>(start), new AtomicReference<>(Duration.ZERO), ZoneOffset.UTC); }

    private MovableClock(AtomicReference<Instant> now, AtomicReference<Duration> step, ZoneId zone) {
        this.now = now; this.step = step; this.zone = zone;
    }

    /** После каждого чтения часы уходят вперёд на {@code by} ({@code Duration.ZERO} — стоят). */
    public MovableClock stepEveryRead(Duration by) { step.set(by); return this; }

    /** Поставить часы на момент. */
    public MovableClock set(Instant moment) { now.set(moment); return this; }

    /** Подвинуть часы вперёд (или назад — отрицательной длительностью). */
    public MovableClock advance(Duration by) { now.updateAndGet(t -> t.plus(by)); return this; }

    @Override public Instant instant() { Duration by = step.get(); return now.getAndUpdate(t -> t.plus(by)); }
    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId other) { return new MovableClock(now, step, other); }
}
