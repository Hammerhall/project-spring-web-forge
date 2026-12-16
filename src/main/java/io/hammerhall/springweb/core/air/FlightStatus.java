package io.hammerhall.springweb.core.air;

/** Состояние рейса, как его ведёт диспетчерская. */
public enum FlightStatus {
    /** По расписанию. */
    SCHEDULED,
    /** Задержан: ожидаемое время позже расписания. */
    DELAYED,
    /** Сменился выход на посадку. */
    GATE_CHANGED,
    /** Уходит на запасной аэродром. */
    DIVERTED,
    /** Отменён; рейс остаётся в расписании со статусом. */
    CANCELLED,
    /** Вылетел. */
    DEPARTED,
    /** Прибыл. */
    ARRIVED
}
