package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Онлайн-касса: чек по заказу. Касса отвечает медленно — сколько, решает проверка. */
public final class CashRegister {

    /** Чек: заказ, фискальный номер, сумма, строки чека, когда пробит. */
    public record Receipt(long order, String fiscalNumber, BigDecimal total, List<String> lines, Instant at) {
        public Receipt { lines = List.copyOf(lines); }
    }

    /** Задержка кассы: проверка решает, когда касса ответит. */
    public interface Gate { void pass(); }

    private final Map<Long, Receipt> receipts = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Gate gate;

    public CashRegister(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: чек заказа. */
    public CashRegister put(Receipt r) { receipts.put(r.order(), r); return this; }

    /**
     * Чек по заказу. Нет такого заказа — {@link NotFound} {@code ORDER} сразу; есть — после задержки кассы. Журнал:
     * {@code receipt 100001}.
     */
    public Receipt receipt(long order) {
        log.add("receipt " + order);
        Receipt r = receipts.get(order);
        if (r == null) throw new NotFound(NotFound.Kind.ORDER, order);
        gate.pass();
        return r;
    }
}
