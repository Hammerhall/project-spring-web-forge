package io.hammerhall.springweb.core.air;

/** Состояние перелёта в брони. */
public enum SegmentStatus {
    /** Подтверждён, ещё не выполнен. */
    CONFIRMED,
    /** Выполнен: пассажир уже слетал. */
    FLOWN,
    /** Отменён. */
    CANCELLED
}
