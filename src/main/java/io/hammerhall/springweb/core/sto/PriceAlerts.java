package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

/** Подписки покупателя на снижение цены: «сообщите, когда товар подешевеет до …». */
public final class PriceAlerts {

    /** Подписка: номер, товар, желаемая цена, когда заведена. */
    public record PriceAlert(long id, String sku, BigDecimal target, Instant createdAt) {}

    private final Map<Long, PriceAlert> alerts = new TreeMap<>();
    private final AtomicLong ids = new AtomicLong(201);
    private final CallLog log;
    private final Clock clock;

    public PriceAlerts(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /**
     * Для проверки: положить подписку как есть. Следующий номер новой подписки — выше положенной: подписка с номером
     * 230 сдвигает новые на 231, с номером ниже 201 — ничего не меняет.
     */
    public synchronized PriceAlerts put(PriceAlert a) {
        alerts.put(a.id(), a);
        ids.accumulateAndGet(a.id() + 1, Math::max);
        return this;
    }

    /** Все подписки по номеру. Журнал: {@code alerts}. */
    public synchronized List<PriceAlert> all() {
        log.add("alerts");
        return List.copyOf(alerts.values());
    }

    /** Новая подписка. Журнал: {@code alert-create TV-55 39990.00}. */
    public synchronized PriceAlert create(String sku, BigDecimal target) {
        log.add("alert-create " + sku + " " + target);
        PriceAlert a = new PriceAlert(ids.getAndIncrement(), sku, target, clock.instant());
        alerts.put(a.id(), a);
        return a;
    }

    /** Другая желаемая цена; нет подписки — {@link NotFound} {@code PRICE_ALERT}. Журнал: {@code alert-change 201 35990.00}. */
    public synchronized PriceAlert change(long id, BigDecimal target) {
        log.add("alert-change " + id + " " + target);
        PriceAlert a = alert0(id);
        PriceAlert changed = new PriceAlert(a.id(), a.sku(), target, a.createdAt());
        alerts.put(id, changed);
        return changed;
    }

    /** Удалить подписку; нет — {@link NotFound} {@code PRICE_ALERT}. Журнал: {@code alert-delete 201}. */
    public synchronized void delete(long id) {
        log.add("alert-delete " + id);
        alert0(id);
        alerts.remove(id);
    }

    private PriceAlert alert0(long id) {
        PriceAlert a = alerts.get(id);
        if (a == null) throw new NotFound(NotFound.Kind.PRICE_ALERT, id);
        return a;
    }
}
