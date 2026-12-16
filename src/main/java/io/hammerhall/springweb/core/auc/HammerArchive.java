package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Архив молотка: проданные лоты прошлых торгов и поправки к итогам. Поиск — «как в базе»: условия, сортировка,
 * смещение и предел; сколько всего — отдельным обращением {@link #count}.
 */
public final class HammerArchive {

    /**
     * Итог продажи лота: торги, лот, дата торгов, отдел, мастер, название, цена молотка, покупатель (клиент и паддл),
     * время удара — с точностью до долей секунды.
     */
    public record Result(String sale, int lot, LocalDate date, String department, Long maker, String title,
                         Money hammer, Long buyer, Integer paddle, Instant at) {}

    /** Поправка к итогу после торгов: новая цена, причина, время поправки. */
    public record Amendment(String sale, int lot, Money hammer, String reason, Instant at) {}

    /** Условия поиска; {@code null} — условия нет. Цены и даты — включительно. */
    public record Filter(String department, Long maker, Money hammerFrom, Money hammerTo, LocalDate from, LocalDate to) {
        public static Filter any() { return new Filter(null, null, null, null, null, null); }
    }

    /** Порядок поиска. При равенстве — по торгам и номеру лота. */
    public enum Sort { DATE, HAMMER }

    private final List<Result> results = new CopyOnWriteArrayList<>();
    private final List<Amendment> amendments = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public HammerArchive(CallLog log) { this.log = log; }

    /** Для проверки: итог продажи. */
    public HammerArchive put(Result r) { results.add(r); return this; }

    /** Для проверки: поправка к итогу. */
    public HammerArchive put(Amendment a) { amendments.add(a); return this; }

    /** До {@code limit} итогов по условиям, в порядке {@code sort}, пропустив {@code offset} первых. */
    public List<Result> search(Filter filter, Sort sort, boolean descending, int offset, int limit) {
        log.add("archive-search " + sort + " " + (descending ? "desc" : "asc") + " " + offset + " " + limit);
        Comparator<Result> order = (sort == Sort.HAMMER
                ? Comparator.comparing(Result::hammer).thenComparing(Result::date)
                : Comparator.comparing(Result::date).thenComparing(Result::hammer));
        if (descending) order = order.reversed();
        order = order.thenComparing(Result::sale).thenComparingInt(Result::lot);
        return results.stream().filter(matches(filter)).sorted(order).skip(Math.max(offset, 0)).limit(Math.max(limit, 0))
                .toList();
    }

    /** Сколько итогов подходит под условия. */
    public int count(Filter filter) {
        log.add("archive-count");
        return (int) results.stream().filter(matches(filter)).count();
    }

    /** Итоги торгов по номерам лотов. */
    public List<Result> ofSale(String sale) {
        log.add("results " + sale);
        return results.stream().filter(r -> r.sale().equals(sale)).sorted(Comparator.comparingInt(Result::lot)).toList();
    }

    /** Поправки к итогам торгов по времени. */
    public List<Amendment> amendments(String sale) {
        log.add("amendments " + sale);
        return amendments.stream().filter(a -> a.sale().equals(sale)).sorted(Comparator.comparing(Amendment::at)).toList();
    }

    /** Последняя продажа мастера (по времени удара), если была. */
    public Optional<Result> lastHammer(long maker) {
        log.add("last-hammer " + maker);
        return last(Set.of(maker)).values().stream().findFirst();
    }

    /** Последние продажи мастеров набора — одним обращением; у кого продаж не было, в ответе нет. */
    public Map<Long, Result> lastHammers(Collection<Long> makers) {
        log.add("last-hammers " + Lots.join(makers));
        return last(Set.copyOf(makers));
    }

    private Map<Long, Result> last(Set<Long> makers) {
        Map<Long, Result> found = new LinkedHashMap<>();
        results.stream().filter(r -> r.maker() != null && makers.contains(r.maker()))
                .sorted(Comparator.comparing(Result::at))
                .forEach(r -> found.put(r.maker(), r));
        return found;
    }

    private static Predicate<Result> matches(Filter f) {
        return r -> (f.department() == null || f.department().equals(r.department()))
                && (f.maker() == null || f.maker().equals(r.maker()))
                && (f.hammerFrom() == null || !r.hammer().isLessThan(f.hammerFrom()))
                && (f.hammerTo() == null || !f.hammerTo().isLessThan(r.hammer()))
                && (f.from() == null || !r.date().isBefore(f.from()))
                && (f.to() == null || !r.date().isAfter(f.to()));
    }
}
