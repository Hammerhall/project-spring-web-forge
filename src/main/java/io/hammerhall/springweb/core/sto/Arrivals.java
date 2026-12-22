package io.hammerhall.springweb.core.sto;

import java.util.List;

/**
 * Новинки магазина — окно в витрину ({@link Assortment}): товары по условиям, от новых поступлений к старым. Чтение
 * не мгновенное: ответ — витрина на начало чтения, а пока он идёт к тому, кто спросил, товары поступают, дорожают и
 * уходят. Обращения пишет в журнал витрина.
 */
public final class Arrivals {

    /** Дорога ответа: зовётся после каждого чтения товаров, когда ответ уже собран. В проверке — что случилось за это время. */
    public interface Gate { void pass(); }

    private final Assortment assortment;
    private final Gate gate;

    /** Чтение без остановок. */
    public Arrivals(Assortment assortment) { this(assortment, () -> { }); }

    public Arrivals(Assortment assortment, Gate gate) {
        this.assortment = assortment;
        this.gate = gate;
    }

    /**
     * До {@code limit} товаров по условиям, от новых к старым, только с номером поступления меньше {@code below}
     * ({@code null} — с самого нового). Журнал: {@code arrivals <условия> 1042 20}.
     */
    public List<Assortment.ShelfItem> below(Assortment.Filter filter, Long below, int limit) {
        List<Assortment.ShelfItem> found = assortment.arrivals(filter, below, limit);
        gate.pass();
        return found;
    }

    /**
     * До {@code limit} товаров по условиям, от новых к старым, пропустив {@code skip} первых. Журнал:
     * {@code page <условия> NEWEST 40 20}.
     */
    public List<Assortment.ShelfItem> skipping(Assortment.Filter filter, int skip, int limit) {
        List<Assortment.ShelfItem> found = assortment.page(filter, Assortment.Sort.NEWEST, skip, limit);
        gate.pass();
        return found;
    }

    /**
     * Номер последнего изменения витрины: растёт с каждым товаром, который поступил, изменился или ушёл. Дёшево, без
     * дороги. Журнал: {@code shelf-revision}.
     */
    public long revision() { return assortment.revision(); }
}
