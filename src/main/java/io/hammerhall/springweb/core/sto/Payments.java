package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Платежи по заказам: оплата, которую начинает магазин, и платежи, о которых сообщает платёжный шлюз (карта,
 * СБП). Статус платежа — строкой шлюза ({@code created}, {@code authorized}, {@code paid}, {@code refunded},
 * {@code expired}, {@code cancelled}, …): ядро его не толкует.
 */
public final class Payments {

    /** Платёж: номер (магазина или шлюза), заказ, сумма, способ, статус, когда записан, {@code version}. */
    public record Payment(String id, long order, BigDecimal amount, String method, String status, Instant at, long version) {}

    private final Map<String, Payment> payments = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(70_001);
    private final CallLog log;
    private final Clock clock;

    public Payments(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить платёж как есть. */
    public Payments put(Payment p) { payments.put(p.id(), p); return this; }

    /**
     * Оплатить заказ — настоящее списание, каждый вызов — новый платёж ({@code P-70001}, статус {@code paid}).
     * Сумма не больше нуля — {@link IllegalArgumentException}. Журнал: {@code pay 100001 4990.00 card}.
     */
    public Payment pay(long order, BigDecimal amount, String method) {
        log.add("pay " + order + " " + amount + " " + method);
        if (amount.signum() <= 0) throw new IllegalArgumentException("сумма оплаты — больше нуля: " + amount);
        Payment p = new Payment("P-" + ids.getAndIncrement(), order, amount, method, "paid", clock.instant(), 1);
        payments.put(p.id(), p);
        return p;
    }

    /** Платёж по номеру; ядро о нём не знает — пусто. Журнал: {@code payment sbp-81f2}. */
    public Optional<Payment> payment(String id) {
        log.add("payment " + id);
        return Optional.ofNullable(id == null ? null : payments.get(id));
    }

    /**
     * Записать платёж шлюза с этим статусом — новый или поверх прежнего, без проверок порядка статусов; способ —
     * прежний или {@code gateway}, версия — прежняя плюс один. Журнал: {@code payment-record sbp-81f2 paid}.
     */
    public synchronized Payment record(String id, long order, BigDecimal amount, String status) {
        log.add("payment-record " + id + " " + status);
        Payment old = payments.get(id);
        Payment p = new Payment(id, order, amount, old == null ? "gateway" : old.method(), status, clock.instant(),
                old == null ? 1 : old.version() + 1);
        payments.put(id, p);
        return p;
    }
}
