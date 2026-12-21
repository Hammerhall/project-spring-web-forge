package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ценовые полосы разделов — отметки «до 20 000 ₽», «20 000 – 50 000 ₽» на боковой панели раздела. У каждого раздела
 * полосы свои; сколько в какой полосе товаров, ядро не считает.
 */
public final class PriceBands {

    /**
     * Полоса: короткое имя ({@code code}), с какой цены она начинается ({@code from}) и с какой цены начинается
     * следующая ({@code to}; {@code null} — полоса последняя).
     */
    public record Band(String code, BigDecimal from, BigDecimal to) {}

    private final Map<Long, List<Band>> bands = new ConcurrentHashMap<>();
    private final CallLog log;

    public PriceBands(CallLog log) { this.log = log; }

    /** Для проверки: полосы раздела, от дешёвых к дорогим. */
    public PriceBands put(long category, List<Band> list) { bands.put(category, List.copyOf(list)); return this; }

    /** Полосы раздела, от дешёвых к дорогим; нет раздела — {@link NotFound} {@code CATEGORY}. Журнал: {@code price-bands 12}. */
    public List<Band> of(long category) {
        log.add("price-bands " + category);
        List<Band> list = bands.get(category);
        if (list == null) throw new NotFound(NotFound.Kind.CATEGORY, category);
        return list;
    }
}
