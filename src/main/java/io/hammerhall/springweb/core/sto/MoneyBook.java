package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Книга денег по заказам: сколько списано с покупателей и сколько им возвращено. Каждая запись — деньги: книга
 * пишет, что велено, ничего не сверяя и не сравнивая с прежними записями.
 */
public final class MoneyBook {

    /** Запись: платёж у шлюза, заказ, сумма. */
    public record Entry(String payment, long order, BigDecimal amount) {}

    private final List<Entry> charges = new ArrayList<>();
    private final List<Entry> refunds = new ArrayList<>();
    private final CallLog log;
    private int busy;

    public MoneyBook(CallLog log) { this.log = log; }

    /**
     * Для проверки: следующие {@code times} записей, списаний или возвратов, книга не возьмёт; дальше — как обычно.
     */
    public synchronized void busy(int times) { busy = times; }

    /** Записать списание; книга занята — {@link MoneyBookBusy}. Журнал: {@code charge pay-77 100231 4990.00}. */
    public synchronized void charge(String payment, long order, BigDecimal amount) {
        log.add("charge " + payment + " " + order + " " + amount);
        take(payment);
        charges.add(new Entry(payment, order, amount));
    }

    /** Записать возврат; книга занята — {@link MoneyBookBusy}. Журнал: {@code money-back pay-77 100231 990.00}. */
    public synchronized void refund(String payment, long order, BigDecimal amount) {
        log.add("money-back " + payment + " " + order + " " + amount);
        take(payment);
        refunds.add(new Entry(payment, order, amount));
    }

    /** Списания по заказу, по порядку записи; нет — пустой список. Журнал: {@code charges-of 100231}. */
    public synchronized List<Entry> charges(long order) {
        log.add("charges-of " + order);
        return charges.stream().filter(e -> e.order() == order).toList();
    }

    /** Возвраты по заказу, по порядку записи; нет — пустой список. Журнал: {@code refunds-of 100231}. */
    public synchronized List<Entry> refunds(long order) {
        log.add("refunds-of " + order);
        return refunds.stream().filter(e -> e.order() == order).toList();
    }

    private void take(String payment) {
        if (busy > 0) {
            busy--;
            throw new MoneyBookBusy(payment);
        }
    }
}
