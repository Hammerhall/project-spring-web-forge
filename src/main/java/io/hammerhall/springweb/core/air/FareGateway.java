package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;

/** Касса авиакомпании: платёж по брони проходит через неё. Касса работает, ломается и молчит — как велит проверка. */
public final class FareGateway {

    private enum State { WORKS, DOWN, SILENT }

    private final Bookings bookings;
    private final CallLog log;
    private volatile State state = State.WORKS;

    public FareGateway(CallLog log, Bookings bookings) { this.log = log; this.bookings = bookings; }

    /** Для проверки: касса работает. */
    public FareGateway works() { state = State.WORKS; return this; }

    /** Для проверки: касса сломана. */
    public FareGateway breaks() { state = State.DOWN; return this; }

    /** Для проверки: касса молчит. */
    public FareGateway silent() { state = State.SILENT; return this; }

    /**
     * Оплатить бронь. Касса сломана — {@link GatewayDown}, молчит — {@link GatewayTimeout}; брони нет —
     * {@link BookingNotFound}, её уже не оплачивают — {@link BookingNotPayable}. Журнал: {@code gateway <код>}.
     */
    public Bookings.Payment pay(String pnr) {
        log.add("gateway " + pnr);
        switch (state) {
            case DOWN -> throw new GatewayDown(pnr);
            case SILENT -> throw new GatewayTimeout(pnr);
            case WORKS -> { }
        }
        return bookings.pay(pnr);
    }
}
