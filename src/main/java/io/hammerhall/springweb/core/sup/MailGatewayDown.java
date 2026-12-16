package io.hammerhall.springweb.core.sup;

/**
 * Сбой почтового шлюза: письмо не ушло в исходящие, и ничего не записано — ни сообщение, ни письмо. Это не отказ
 * по правилу, а сбой: тот же вызов позже может пройти.
 */
public final class MailGatewayDown extends RuntimeException {
    private final long ticket;

    public MailGatewayDown(long ticket) {
        super("почтовый шлюз не ответил, заявка " + ticket, null, false, false);
        this.ticket = ticket;
    }

    public long ticket() { return ticket; }
}
