package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Возвраты: можно ли вернуть товар и куда нести; возврат денег за часть заказа. */
public final class Returns {

    /** Решение по возврату: можно ли, почему, куда нести ({@code null} — никуда). */
    public record Decision(boolean allowed, String reason, String dropOff) {}

    /** Возврат денег: номер, заказ, сумма, какие товары, когда. */
    public record Refund(long id, long order, BigDecimal amount, List<String> skus, Instant at) {
        public Refund { skus = List.copyOf(skus); }
    }

    /** Сколько дней с покупки товар можно вернуть. */
    public static final int RETURN_DAYS = 14;

    private final Map<Long, BigDecimal> paid = new ConcurrentHashMap<>();
    private final Map<Long, BigDecimal> refunded = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(800_001);
    private final CallLog log;
    private final Clock clock;

    public Returns(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: сколько оплачено по заказу. */
    public Returns paid(long order, BigDecimal amount) { paid.put(order, amount); return this; }

    /**
     * Решение по возврату: больше {@link #RETURN_DAYS} дней — нельзя; упаковка вскрыта — можно, в сервисный центр
     * на проверку; иначе — можно, в любой пункт выдачи. Отрицательные дни — {@link IllegalArgumentException}.
     * Журнал: {@code return-check KR-100001 TV-55}.
     */
    public Decision check(String order, String sku, int days, boolean opened) {
        log.add("return-check " + order + " " + sku);
        if (days < 0) throw new IllegalArgumentException("дней с покупки не бывает меньше нуля: " + days);
        if (days > RETURN_DAYS) return new Decision(false, "прошло больше " + RETURN_DAYS + " дней", null);
        if (opened) return new Decision(true, "упаковка вскрыта — нужна проверка качества", "сервисный центр");
        return new Decision(true, "товар в заводской упаковке", "любой пункт выдачи");
    }

    /**
     * Вернуть деньги — настоящий возврат, каждый вызов — новый. Сверх оставшегося оплаченного —
     * {@link RefundExceedsPaid}; по заказу ничего не оплачено — {@link NotFound} {@code ORDER}; сумма не больше нуля —
     * {@link IllegalArgumentException}. Журнал: {@code refund 100001 1990.00}.
     */
    public synchronized Refund refund(long order, BigDecimal amount, List<String> skus) {
        log.add("refund " + order + " " + amount);
        if (amount.signum() <= 0) throw new IllegalArgumentException("сумма возврата — больше нуля: " + amount);
        BigDecimal total = paid.get(order);
        if (total == null) throw new NotFound(NotFound.Kind.ORDER, order);
        BigDecimal left = total.subtract(refunded.getOrDefault(order, BigDecimal.ZERO));
        if (amount.compareTo(left) > 0) throw new RefundExceedsPaid(order, left);
        refunded.merge(order, amount, BigDecimal::add);
        return new Refund(ids.getAndIncrement(), order, amount, skus, clock.instant());
    }
}
