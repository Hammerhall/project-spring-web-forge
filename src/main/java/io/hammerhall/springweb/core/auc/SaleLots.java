package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Лоты торгов в порядке каталога. Ключ сортировки — строка, порядок — как у {@link String#compareTo}.
 * Новые лоты встают в середину (номер с литерой: 105A), снятые исчезают.
 */
public final class SaleLots {

    public record SaleLot(String number, String sortKey, String title, String startPrice) {}

    private final Map<Integer, TreeMap<String, SaleLot>> sales = new TreeMap<>();
    private final Map<Integer, AtomicLong> revisions = new TreeMap<>();
    private final CallLog log;

    public SaleLots(CallLog log) { this.log = log; }

    /** Для проверки: добавить или снять лот; каждое изменение двигает ревизию торгов. */
    public synchronized SaleLots insert(int sale, SaleLot lot) {
        sales.computeIfAbsent(sale, s -> new TreeMap<>()).put(lot.sortKey(), lot);
        revisions.computeIfAbsent(sale, s -> new AtomicLong()).incrementAndGet();
        return this;
    }

    public synchronized SaleLots withdraw(int sale, String sortKey) {
        sales.getOrDefault(sale, new TreeMap<>()).remove(sortKey);
        revisions.computeIfAbsent(sale, s -> new AtomicLong()).incrementAndGet();
        return this;
    }

    /** До {@code limit} лотов строго после ключа {@code sortKey}; {@code null} — с начала. */
    public synchronized List<SaleLot> after(int sale, String sortKey, int limit) {
        log.add("after " + sale + " " + sortKey + " " + limit);
        TreeMap<String, SaleLot> all = sales.getOrDefault(sale, new TreeMap<>());
        var tail = sortKey == null ? all : all.tailMap(sortKey, false);
        return tail.values().stream().limit(limit).toList();
    }

    /** До {@code limit} лотов, пропустив {@code offset} первых. */
    public synchronized List<SaleLot> page(int sale, int offset, int limit) {
        log.add("page " + sale + " " + offset + " " + limit);
        return new ArrayList<>(sales.getOrDefault(sale, new TreeMap<>()).values()).stream().skip(offset).limit(limit).toList();
    }

    public synchronized int count(int sale) {
        log.add("count " + sale);
        return sales.getOrDefault(sale, new TreeMap<>()).size();
    }

    /** Номер последнего изменения торгов. Дёшево: в бюджет обращений не входит. */
    public synchronized long revision(int sale) {
        log.add("revision " + sale);
        return revisions.computeIfAbsent(sale, s -> new AtomicLong()).get();
    }
}
