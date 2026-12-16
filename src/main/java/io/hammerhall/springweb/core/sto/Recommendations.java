package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Подборщик «вам может понравиться»: лента товаров покупателя. Подборщик выдаёт товары по одному; каждая выдача —
 * работа подборщика, ядро их считает.
 */
public final class Recommendations {

    /** Выдача ленты с какой-то позиции: следующий товар или пусто, если лента кончилась. */
    public interface Picker {
        /** Следующий товар ленты. Журнал: {@code pick 7 12} (покупатель, позиция). */
        Optional<Assortment.ShelfItem> next();
    }

    private final Map<Long, List<Assortment.ShelfItem>> feeds = new ConcurrentHashMap<>();
    private final CallLog log;

    public Recommendations(CallLog log) { this.log = log; }

    /** Для проверки: лента покупателя. */
    public Recommendations put(long customer, List<Assortment.ShelfItem> items) { feeds.put(customer, List.copyOf(items)); return this; }

    /** Выдавать ленту покупателя с позиции {@code position} (с нуля). Сам старт ничего не выдаёт и в журнал не пишет. */
    public Picker from(long customer, int position) {
        if (position < 0) throw new IllegalArgumentException("позиция — с нуля: " + position);
        List<Assortment.ShelfItem> feed = feeds.getOrDefault(customer, List.of());
        AtomicInteger at = new AtomicInteger(position);
        return () -> {
            int i = at.getAndIncrement();
            log.add("pick " + customer + " " + i);
            return i < feed.size() ? Optional.of(feed.get(i)) : Optional.empty();
        };
    }

    /** Вся лента сразу — подборщик выдаёт её целиком. Журнал: {@code recommend-all 7}. */
    public List<Assortment.ShelfItem> all(long customer) {
        log.add("recommend-all " + customer);
        return feeds.getOrDefault(customer, List.of());
    }

    /** Сколько товаров в ленте — подборщик для этого проходит её целиком. Журнал: {@code recommend-count 7}. */
    public int count(long customer) {
        log.add("recommend-count " + customer);
        return feeds.getOrDefault(customer, List.of()).size();
    }
}
