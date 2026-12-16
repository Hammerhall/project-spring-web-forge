package io.hammerhall.springweb.core.sup;

/**
 * Статус заявки: {@code new → open → pending / on-hold → solved → closed}. {@code PENDING} — ждём ответа клиента,
 * {@code ON_HOLD} — ждём подрядчика или другую службу.
 */
public enum TicketStatus {
    NEW("new"), OPEN("open"), PENDING("pending"), ON_HOLD("on-hold"), SOLVED("solved"), CLOSED("closed");

    private final String code;

    TicketStatus(String code) { this.code = code; }

    /** Код статуса, как его пишут люди и порталы: {@code new}, {@code on-hold}, … */
    public String code() { return code; }
}
