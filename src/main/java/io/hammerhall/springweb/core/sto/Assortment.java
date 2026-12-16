package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Витрина магазина: товары, как их показывают в списках, подборе и поиске. Выборки дорогие — каждая стоит прохода
 * по витрине; проверка считает обращения.
 */
public final class Assortment {

    /**
     * Товар на витрине. {@code brand} и {@code category} — короткие имена, {@code price} — цена на витрине с НДС,
     * {@code rating} — средняя оценка, {@code arrival} — номер поступления (у нового товара больше), {@code arrivedAt}
     * — когда поступил, {@code inStock} — есть ли в наличии.
     */
    public record ShelfItem(String sku, String title, String brand, String category, BigDecimal price, double rating,
                            long arrival, Instant arrivedAt, boolean inStock) {}

    /**
     * Условия выборки; {@code null} (и пустой набор брендов) — нет условия. Цена — от {@code priceFrom} до
     * {@code priceTo} включительно; {@code category} — товары ровно этого раздела.
     */
    public record Filter(String category, Set<String> brands, BigDecimal priceFrom, BigDecimal priceTo, Boolean inStock) {
        public Filter { brands = brands == null ? Set.of() : Set.copyOf(brands); }

        /** Все товары раздела. */
        public static Filter category(String category) { return new Filter(category, null, null, null, null); }

        boolean test(ShelfItem i) {
            return (category == null || category.equals(i.category()))
                    && (brands.isEmpty() || brands.contains(i.brand()))
                    && (priceFrom == null || i.price().compareTo(priceFrom) >= 0)
                    && (priceTo == null || i.price().compareTo(priceTo) <= 0)
                    && (inStock == null || inStock == i.inStock());
        }
    }

    /** Порядок страницы: цена по возрастанию, по убыванию, сначала новые, сначала с высокой оценкой. */
    public enum Sort { PRICE, PRICE_DESC, NEWEST, RATING }

    /** Поля поиска {@link #find}: цена и оценка — числа, бренд и раздел — текст. */
    public static final Map<String, Query.Kind> FIELDS = Map.of(
            "price", Query.Kind.NUMBER, "rating", Query.Kind.NUMBER,
            "brand", Query.Kind.TEXT, "category", Query.Kind.TEXT);

    private final Map<String, ShelfItem> items = new TreeMap<>();
    private final CallLog log;
    private String weekly;
    private long revision;

    public Assortment(CallLog log) { this.log = log; }

    /** Для проверки: положить товар на витрину (или заменить); двигает ревизию витрины. */
    public synchronized Assortment put(ShelfItem item) { items.put(item.sku(), item); revision++; return this; }

    /** Для проверки: убрать товар с витрины; двигает ревизию. */
    public synchronized Assortment remove(String sku) { items.remove(sku); revision++; return this; }

    /** Для проверки: выбрать товар недели. */
    public synchronized Assortment chooseWeekly(String sku) { weekly = sku; return this; }

    /** Товар недели; не выбран — {@link NotFound} {@code PRODUCT}. Журнал: {@code weekly}. */
    public synchronized ShelfItem weeklyFind() {
        log.add("weekly");
        ShelfItem i = weekly == null ? null : items.get(weekly);
        if (i == null) throw new NotFound(NotFound.Kind.PRODUCT, "weekly");
        return i;
    }

    /** Товары бренда по коду товара. Журнал: {@code brand-items samsung}. */
    public synchronized List<ShelfItem> byBrand(String brand) {
        log.add("brand-items " + brand);
        return items.values().stream().filter(i -> i.brand().equals(brand)).toList();
    }

    /** Вся выборка по условиям — по коду товара. Журнал: {@code select <условия>}. */
    public synchronized List<ShelfItem> select(Filter filter) {
        log.add("select " + filter);
        return stream(filter).toList();
    }

    /** Сколько товаров в выборке. Тоже проход по витрине. Журнал: {@code count <условия>}. */
    public synchronized int count(Filter filter) {
        log.add("count " + filter);
        return (int) stream(filter).count();
    }

    /**
     * До {@code limit} товаров выборки в порядке {@code sort}, пропустив {@code offset} первых; при равных — по коду
     * товара. Журнал: {@code page <условия> PRICE 40 20}.
     */
    public synchronized List<ShelfItem> page(Filter filter, Sort sort, int offset, int limit) {
        log.add("page " + filter + " " + sort + " " + offset + " " + limit);
        return stream(filter).sorted(order(sort)).skip(offset).limit(limit).toList();
    }

    /**
     * Новинки: до {@code limit} товаров выборки от новых к старым (по убыванию {@code arrival}), строго после
     * поступления {@code after} в этом порядке — то есть с меньшим номером; {@code null} — с самого нового.
     * Журнал: {@code arrivals <условия> 1042 20}.
     */
    public synchronized List<ShelfItem> arrivals(Filter filter, Long after, int limit) {
        log.add("arrivals " + filter + " " + after + " " + limit);
        return stream(filter).filter(i -> after == null || i.arrival() < after)
                .sorted(Comparator.comparingLong(ShelfItem::arrival).reversed()).limit(limit).toList();
    }

    /** Номер последнего изменения витрины: растёт с каждым товаром, который положили или убрали. Дёшево. Журнал: {@code shelf-revision}. */
    public synchronized long revision() {
        log.add("shelf-revision");
        return revision;
    }

    /** Товары, в названии которых есть все слова строки (без учёта регистра); пустая строка — ничего. Журнал: {@code search ноутбук}. */
    public synchronized List<ShelfItem> search(String text) {
        log.add("search " + text);
        List<String> words = text == null ? List.of()
                : Stream.of(text.toLowerCase(Locale.ROOT).split("\\s+")).filter(w -> !w.isEmpty()).toList();
        if (words.isEmpty()) return List.of();
        return items.values().stream()
                .filter(i -> words.stream().allMatch(w -> i.title().toLowerCase(Locale.ROOT).contains(w))).toList();
    }

    /**
     * Товары по разобранному условию ({@link Query}): слова и фразы — в названии, поля — {@link #FIELDS}. Порядок —
     * по коду товара. Журнал: {@code find <условие>}.
     */
    public synchronized List<ShelfItem> find(Query query) {
        log.add("find " + query);
        return items.values().stream().filter(i -> Queries.test(query, FIELDS, f -> switch (f) {
            case "price" -> i.price();
            case "rating" -> BigDecimal.valueOf(i.rating());
            case "brand" -> i.brand();
            case "category" -> i.category();
            default -> null;
        }, i.title())).toList();
    }

    private Stream<ShelfItem> stream(Filter filter) { return items.values().stream().filter(filter::test); }

    private static Comparator<ShelfItem> order(Sort sort) {
        Comparator<ShelfItem> bySku = Comparator.comparing(ShelfItem::sku);
        return switch (sort) {
            case PRICE -> Comparator.comparing(ShelfItem::price).thenComparing(bySku);
            case PRICE_DESC -> Comparator.comparing(ShelfItem::price).reversed().thenComparing(bySku);
            case NEWEST -> Comparator.comparingLong(ShelfItem::arrival).reversed().thenComparing(bySku);
            case RATING -> Comparator.comparingDouble(ShelfItem::rating).reversed().thenComparing(bySku);
        };
    }
}
