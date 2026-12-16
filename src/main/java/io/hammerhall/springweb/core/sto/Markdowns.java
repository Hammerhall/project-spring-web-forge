package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Уценка товаров в магазинах сети (выставочные образцы). Каждая уценка — настоящая: цена в магазине меняется,
 * повторный вызов уценит ещё раз.
 */
public final class Markdowns {

    /** Цена товара в магазине сети и его закупочная цена. */
    public record StorePrice(String store, String sku, BigDecimal price, BigDecimal purchase) {}

    /** Проведённая уценка: номер, магазин, товар, цена была и стала, когда. */
    public record Markdown(long id, String store, String sku, BigDecimal was, BigDecimal now, Instant at) {}

    private record Key(String store, String sku) {}

    private final Map<Key, StorePrice> prices = new ConcurrentHashMap<>();
    private final Set<Integer> failing = ConcurrentHashMap.newKeySet();
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicLong ids = new AtomicLong(9_001);
    private final CallLog log;
    private final Clock clock;

    public Markdowns(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: цена в магазине. */
    public Markdowns put(StorePrice p) { prices.put(new Key(p.store(), p.sku()), p); return this; }

    /**
     * Для проверки: какие по счёту вызовы {@link #markdown} (с единицы, за всё время службы) оборвутся сбоем —
     * {@link IllegalStateException}, ничего не уценив.
     */
    public Markdowns failOnCalls(Integer... callNumbers) { failing.addAll(Set.of(callNumbers)); return this; }

    /** Цена в магазине; нет — {@link NotFound} {@code STORE_PRICE}. Журнал: {@code store-price msk-tverskaya TV-55}. */
    public StorePrice price(String store, String sku) {
        log.add("store-price " + store + " " + sku);
        return price0(store, sku);
    }

    /**
     * Уценить товар в магазине до {@code newPrice}. Сбой по плану проверки — {@link IllegalStateException}; нет цены —
     * {@link NotFound} {@code STORE_PRICE}; ниже закупочной — {@link BelowPurchasePrice}. Журнал:
     * {@code markdown TV-55 msk-tverskaya 39990.00}.
     */
    public synchronized Markdown markdown(String sku, String store, BigDecimal newPrice) {
        log.add("markdown " + sku + " " + store + " " + newPrice);
        if (failing.contains(calls.incrementAndGet())) throw new IllegalStateException("сбой связи с магазином " + store);
        StorePrice p = price0(store, sku);
        if (newPrice.compareTo(p.purchase()) < 0) throw new BelowPurchasePrice(sku, store, p.purchase());
        prices.put(new Key(store, sku), new StorePrice(store, sku, newPrice, p.purchase()));
        return new Markdown(ids.getAndIncrement(), store, sku, p.price(), newPrice, clock.instant());
    }

    private StorePrice price0(String store, String sku) {
        StorePrice p = prices.get(new Key(store, sku));
        if (p == null) throw new NotFound(NotFound.Kind.STORE_PRICE, store + " " + sku);
        return p;
    }
}
