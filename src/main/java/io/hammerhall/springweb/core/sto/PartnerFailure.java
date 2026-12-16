package io.hammerhall.springweb.core.sto;

/**
 * Сбой у партнёра магазина (служба доставки, банк, перевозчик): чужой сервис ответил ошибкой.
 * Это исключение бросает не ядро, а клиент партнёра, который пишет задача; {@code status} — HTTP-статус партнёра,
 * {@code 0} — ответа не было вовсе.
 */
public final class PartnerFailure extends RuntimeException {
    private final String partner;
    private final int status;

    public PartnerFailure(String partner, int status) {
        super("сбой у партнёра " + partner + ": " + status);
        this.partner = partner;
        this.status = status;
    }

    public String partner() { return partner; }
    public int status() { return status; }
}
