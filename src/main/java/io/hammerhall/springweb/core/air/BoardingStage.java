package io.hammerhall.springweb.core.air;

/** Стадия рейса у выхода на посадку; {@link #toString()} — слово для экрана. */
public enum BoardingStage {
    /** Идёт регистрация. */
    CHECK_IN("Регистрация"),
    /** Пассажиров зовут на борт. */
    BOARDING("Посадка"),
    /** Зовут опаздывающих. */
    LAST_CALL("Последний вызов"),
    /** Выход закрыт, самолёт ещё у терминала. */
    GATE_CLOSED("Выход закрыт"),
    /** Вылет отложен. */
    DELAYED("Задержан"),
    /** Самолёт в воздухе. */
    DEPARTED("Вылетел");

    private final String word;

    BoardingStage(String word) { this.word = word; }

    /** «Посадка». */
    @Override public String toString() { return word; }
}
