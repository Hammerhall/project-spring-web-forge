package io.hammerhall.springweb.core.air;

/** Состояние брони. */
public enum BookingStatus {
    /** Держится без оплаты до {@link Booking#holdUntil()}. */
    HELD,
    /** Принята, но до регистрации нужен документ пассажира. */
    DOCUMENTS_PENDING,
    /** Оплачена, билеты выписаны. */
    TICKETED,
    /** Отменена. */
    CANCELLED,
    /** Снята: срок без оплаты вышел, и ядро это уже отметило. */
    EXPIRED
}
