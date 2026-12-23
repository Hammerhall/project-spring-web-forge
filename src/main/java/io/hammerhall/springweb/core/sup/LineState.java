package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;

/**
 * Телефонная линия поддержки: на связи, на профилактике или упала. Состояние сообщает станция; что с ним делать —
 * решает приложение.
 */
public final class LineState {

    /** Состояние линии. */
    public enum State {
        /** Линия на связи, звонки идут. */
        OPEN,
        /** Линию остановили на профилактику: звонков нет, так и задумано. */
        MAINTENANCE,
        /** Линия упала. */
        DOWN
    }

    private final CallLog log;
    private volatile State state = State.OPEN;

    public LineState(CallLog log) { this.log = log; }

    /** Для проверки: линия теперь в этом состоянии. */
    public LineState put(State state) {
        this.state = state;
        return this;
    }

    /** Что с линией сейчас. В журнал — {@code "line-state"}. */
    public State state() {
        log.add("line-state");
        return state;
    }
}
