package io.hammerhall.springweb.core.air;

/** Вид события рейса. Что лежит в {@link FlightEvent#value()} — сказано у вида; где не сказано — {@code null}. */
public enum FlightEventKind {
    /** Новый выход на посадку; value — выход ({@code "B12"}). */
    GATE_CHANGED,
    /** Посадка в самолёт началась. */
    BOARDING_STARTED,
    /** Посадка в самолёт закончилась. */
    BOARDING_CLOSED,
    /** Рейс задержан; value — причина строкой. */
    DELAYED,
    /** Новое ожидаемое время; value — момент ISO-8601 ({@code "2026-12-16T07:05:00Z"}). */
    RETIMED,
    /** Рейс отменён. */
    CANCELLED,
    /** Самолёт вылетел. */
    DEPARTED,
    /** Самолёт приземлился. */
    LANDED,
    /** Самолёт на стоянке, пассажиры выходят. */
    ARRIVED,
    /** Выдача багажа рейса; value — номер ленты. */
    BAGGAGE_ON_BELT
}
