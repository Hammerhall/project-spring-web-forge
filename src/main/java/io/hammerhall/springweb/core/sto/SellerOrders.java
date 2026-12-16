package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Заказы продавцов площадки — для кабинета продавца: выгрузка за период, поиск, статусы доставки. Новые заказы
 * приходят всё время; номер нового заказа больше.
 */
public final class SellerOrders {

    /**
     * Заказ продавца: номер (у нового больше), продавец, номер для покупателя, статус ({@code paid}, {@code shipped},
     * …), город, покупатель, сумма, когда оформлен, названия товаров.
     */
    public record SellerOrder(long id, long seller, String number, String status, String city, String buyer,
                              BigDecimal total, Instant placedAt, List<String> items) {
        public SellerOrder { items = List.copyOf(items); }
    }

    /** Поля поиска: статус и город — текст, сумма — число. Слова и фразы ищутся в покупателе и товарах. */
    public static final Map<String, Query.Kind> FIELDS = Map.of(
            "status", Query.Kind.TEXT, "city", Query.Kind.TEXT, "total", Query.Kind.NUMBER);

    private final Map<Long, SellerOrder> orders = new TreeMap<>();
    private final Map<Long, String> deliveries = new ConcurrentHashMap<>();
    private final CallLog log;

    public SellerOrders(CallLog log) { this.log = log; }

    /** Для проверки: положить заказ. */
    public synchronized SellerOrders put(SellerOrder o) { orders.put(o.id(), o); return this; }

    /** Для проверки: статус доставки заказа ({@code in_transit}, {@code delivered}, …). */
    public SellerOrders track(long order, String status) { deliveries.put(order, status); return this; }

    /**
     * Заказы продавца, оформленные в {@code [from, to)}, от старых к новым: до {@code limit}, пропустив {@code offset}
     * первых. Журнал: {@code seller-period 15 <from> <to> 0 100}.
     */
    public synchronized List<SellerOrder> period(long seller, Instant from, Instant to, int offset, int limit) {
        log.add("seller-period " + seller + " " + from + " " + to + " " + offset + " " + limit);
        return orders.values().stream()
                .filter(o -> o.seller() == seller && !o.placedAt().isBefore(from) && o.placedAt().isBefore(to))
                .sorted(Comparator.comparing(SellerOrder::placedAt).thenComparingLong(SellerOrder::id))
                .skip(offset).limit(limit).toList();
    }

    /**
     * Заказы продавца по условию ({@code null} — все), от новых к старым: до {@code limit}, пропустив {@code offset}
     * первых. Журнал: {@code seller-find 15 <условие> 0 20}.
     */
    public synchronized List<SellerOrder> find(long seller, Query query, int offset, int limit) {
        log.add("seller-find " + seller + " " + query + " " + offset + " " + limit);
        return newest(seller, query).skip(offset).limit(limit).toList();
    }

    /**
     * Заказы продавца по условию, от новых к старым, строго после заказа {@code after} в этом порядке (то есть с
     * меньшим номером; {@code null} — с самого нового), не больше {@code limit}. Журнал:
     * {@code seller-after 15 <условие> 90412 20}.
     */
    public synchronized List<SellerOrder> after(long seller, Query query, Long after, int limit) {
        log.add("seller-after " + seller + " " + query + " " + after + " " + limit);
        return newest(seller, query).filter(o -> after == null || o.id() < after).limit(limit).toList();
    }

    /** Сколько заказов продавца по условию. Журнал: {@code seller-count 15 <условие>}. */
    public synchronized int count(long seller, Query query) {
        log.add("seller-count " + seller + " " + query);
        return (int) newest(seller, query).count();
    }

    /** Статус доставки заказа; нет — {@link NotFound} {@code ORDER}. Журнал: {@code delivery-status 90412}. */
    public String delivery(long order) {
        log.add("delivery-status " + order);
        String s = deliveries.get(order);
        if (s == null) throw new NotFound(NotFound.Kind.ORDER, order);
        return s;
    }

    /** Статусы доставки нескольких заказов — одним обращением; неизвестных в ответе нет. Журнал: {@code delivery-statuses 3}. */
    public Map<Long, String> deliveries(Collection<Long> orderIds) {
        log.add("delivery-statuses " + orderIds.size());
        Map<Long, String> out = new LinkedHashMap<>();
        for (Long id : orderIds) {
            String s = deliveries.get(id);
            if (s != null) out.put(id, s);
        }
        return out;
    }

    private Stream<SellerOrder> newest(long seller, Query query) {
        return orders.values().stream()
                .filter(o -> o.seller() == seller)
                .filter(o -> query == null || Queries.test(query, FIELDS, f -> switch (f) {
                    case "status" -> o.status();
                    case "city" -> o.city();
                    case "total" -> o.total();
                    default -> null;
                }, o.buyer() + " " + String.join(" ", o.items())))
                .sorted(Comparator.comparingLong(SellerOrder::id).reversed());
    }
}
