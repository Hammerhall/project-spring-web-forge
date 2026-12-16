package io.hammerhall.springweb.core.sup;

import java.time.Instant;
import java.util.function.Consumer;

/**
 * Часы службы поддержки. В проверке — заданное время: неподвижное ({@link #fixed}) или {@link ManualClock}, которые
 * проверка переводит сама.
 */
public interface SupportClock {

    Instant now();

    /**
     * Подписка на ход часов: слушатель получает новое время каждый раз, когда часы переводят. Неподвижные часы
     * не ходят — подписка у них пустая.
     */
    default Subscription onTick(Consumer<Instant> listener) { return Subscription.NONE; }

    /** Часы, которые всегда показывают {@code at}. */
    static SupportClock fixed(Instant at) { return () -> at; }
}
