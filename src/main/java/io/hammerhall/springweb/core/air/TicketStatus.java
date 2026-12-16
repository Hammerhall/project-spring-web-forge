package io.hammerhall.springweb.core.air;

/** Состояние билета. */
public enum TicketStatus {
    /** Действует, пассажир ещё не регистрировался. */
    OPEN,
    /** Пассажир зарегистрирован на рейс. */
    CHECKED_IN,
    /** Пассажир на борту. */
    BOARDED,
    /** Использован: перелёт выполнен. */
    FLOWN,
    /** Обменян на другой билет. */
    EXCHANGED,
    /** Аннулирован. */
    VOID
}
