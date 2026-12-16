package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Предложения продавцов площадки: товар продавца, цена, остаток, условия доставки по городам. Предложение правят и
 * продавец, и его склад; {@code version} растёт с каждой правкой, кто бы её ни сделал.
 */
public final class Offers {

    /** Продавец площадки. */
    public record Seller(long id, String name) {}

    /** Состояние предложения: на площадке, снято. */
    public enum State { ACTIVE, WITHDRAWN }

    /** Условия доставки в город: срок в днях и стоимость. */
    public record CityTerms(int days, BigDecimal cost) {}

    /**
     * Предложение: номер, продавец, товар, название, цена и её валюта ({@code RUB}), остаток, условия доставки по
     * городам (город → условия), состояние, {@code version}.
     */
    public record Offer(long id, long seller, String sku, String title, BigDecimal price, String currency, int stock,
                        Map<String, CityTerms> delivery, State state, long version) {
        public Offer { delivery = delivery == null ? Map.of() : java.util.Collections.unmodifiableMap(new TreeMap<>(delivery)); }
    }

    private final Map<Long, Seller> sellers = new TreeMap<>();
    private final Map<Long, Offer> offers = new TreeMap<>();
    private final CallLog log;

    public Offers(CallLog log) { this.log = log; }

    /** Для проверки: продавец. */
    public synchronized Offers put(Seller s) { sellers.put(s.id(), s); return this; }

    /** Для проверки: предложение как есть. */
    public synchronized Offers put(Offer o) { offers.put(o.id(), o); return this; }

    /** Предложения продавца по номеру; нет продавца — {@link NotFound} {@code SELLER}. Журнал: {@code offers 15}. */
    public synchronized List<Offer> ofSeller(long seller) {
        log.add("offers " + seller);
        if (!sellers.containsKey(seller)) throw new NotFound(NotFound.Kind.SELLER, seller);
        return offers.values().stream().filter(o -> o.seller() == seller).toList();
    }

    /** Предложение в любом состоянии; нет — {@link NotFound} {@code OFFER}. Журнал: {@code offer 501}. */
    public synchronized Offer offer(long id) {
        log.add("offer " + id);
        return offer0(id);
    }

    /**
     * Записать предложение целиком — без сверки версий; номер, продавец и состояние остаются прежними, версия —
     * прежняя плюс один. Снятое — {@link OfferWithdrawn}; цена не больше нуля или отрицательный остаток —
     * {@link IllegalArgumentException}. Журнал: {@code offer-save 501}.
     */
    public synchronized Offer save(Offer changed) {
        log.add("offer-save " + changed.id());
        Offer o = active(changed.id());
        return store(new Offer(o.id(), o.seller(), changed.sku(), changed.title(), checkPrice(changed.price()),
                changed.currency(), checkStock(changed.stock()), changed.delivery(), o.state(), o.version() + 1));
    }

    /** Новая цена. Снятое — {@link OfferWithdrawn}. Журнал: {@code offer-price 501 1990.00}. */
    public synchronized Offer setPrice(long id, BigDecimal price) {
        log.add("offer-price " + id + " " + price);
        Offer o = active(id);
        return store(new Offer(o.id(), o.seller(), o.sku(), o.title(), checkPrice(price), o.currency(), o.stock(),
                o.delivery(), o.state(), o.version() + 1));
    }

    /** Новый остаток (так пишет склад продавца). Снятое — {@link OfferWithdrawn}. Журнал: {@code offer-stock 501 12}. */
    public synchronized Offer setStock(long id, int stock) {
        log.add("offer-stock " + id + " " + stock);
        Offer o = active(id);
        return store(new Offer(o.id(), o.seller(), o.sku(), o.title(), o.price(), o.currency(), checkStock(stock),
                o.delivery(), o.state(), o.version() + 1));
    }

    /** Снять предложение с площадки; уже снятое — как есть. Журнал: {@code offer-withdraw 501}. */
    public synchronized Offer withdraw(long id) {
        log.add("offer-withdraw " + id);
        Offer o = offer0(id);
        if (o.state() == State.WITHDRAWN) return o;
        return store(new Offer(o.id(), o.seller(), o.sku(), o.title(), o.price(), o.currency(), o.stock(), o.delivery(),
                State.WITHDRAWN, o.version() + 1));
    }

    private Offer offer0(long id) {
        Offer o = offers.get(id);
        if (o == null) throw new NotFound(NotFound.Kind.OFFER, id);
        return o;
    }

    private Offer active(long id) {
        Offer o = offer0(id);
        if (o.state() == State.WITHDRAWN) throw new OfferWithdrawn(id);
        return o;
    }

    private Offer store(Offer o) { offers.put(o.id(), o); return o; }

    private static BigDecimal checkPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) throw new IllegalArgumentException("цена — больше нуля: " + price);
        return price;
    }

    private static int checkStock(int stock) {
        if (stock < 0) throw new IllegalArgumentException("остаток не бывает отрицательным: " + stock);
        return stock;
    }
}
