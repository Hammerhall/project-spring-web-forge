package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Предложения на маркетплейсе: название, цена с валютой, остаток и условия доставки по городам. Предложение правят
 * продавец ({@link #save}), его склад ({@link #setStock}) и площадка ({@link #withdraw}) — каждый в своё время;
 * {@code version} растёт с каждой правкой, кто бы её ни сделал.
 */
public final class MarketplaceOffers {

    /** Состояние предложения: на площадке, снято. */
    public enum State { ACTIVE, WITHDRAWN }

    /**
     * Условия доставки в город: срок в днях, стоимость в валюте предложения и часы, в которые привозят
     * ({@code "10-14"}); часов нет — привозят в любое время.
     */
    public record CityTerms(int days, BigDecimal cost, List<String> slots) {
        public CityTerms { slots = slots == null ? List.of() : List.copyOf(slots); }
    }

    /** Предложение; {@code delivery} — город → условия, города по алфавиту. */
    public record Offer(long id, long seller, String title, BigDecimal price, String currency, int stock,
                        Map<String, CityTerms> delivery, State state, long version) {
        public Offer { delivery = delivery == null ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(delivery)); }
    }

    /** Для проверки: предложение уже прочитано, а в руках у того, кто просил, его ещё нет. */
    public interface Gate { void pass(long offer); }

    private final Map<Long, Offer> offers = new TreeMap<>();
    private final CallLog log;
    private final Gate gate;

    public MarketplaceOffers(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: предложение как есть. */
    public synchronized MarketplaceOffers put(Offer o) { offers.put(o.id(), o); return this; }

    /** Предложение в любом состоянии; нет — {@link NotFound} {@code OFFER}. Журнал: {@code market-offer 501}. */
    public Offer offer(long id) {
        log.add("market-offer " + id);
        Offer found = now(id);
        gate.pass(id);
        return found;
    }

    /**
     * Записать предложение продавца целиком; номер, продавец и состояние остаются прежними, версия — плюс один. По
     * порядку: снятое — {@link OfferWithdrawn}; {@code changed.version()} — не та, что у предложения сейчас, —
     * {@link OfferChanged}; пустое название или валюта, цена не больше нуля, отрицательные остаток, срок или стоимость
     * доставки — {@link IllegalArgumentException}. Отказ не меняет ничего. Журнал: {@code market-save 501}.
     */
    public synchronized Offer save(Offer changed) {
        log.add("market-save " + changed.id());
        Offer o = active(changed.id());
        if (changed.version() != o.version()) throw new OfferChanged(o.id(), o.version());
        check(changed);
        return store(new Offer(o.id(), o.seller(), changed.title(), changed.price(), changed.currency(), changed.stock(),
                changed.delivery(), o.state(), o.version() + 1));
    }

    /** Новый остаток — так пишет склад продавца. Снятое — {@link OfferWithdrawn}. Журнал: {@code market-stock 501 12}. */
    public synchronized Offer setStock(long id, int stock) {
        log.add("market-stock " + id + " " + stock);
        Offer o = active(id);
        if (stock < 0) throw new IllegalArgumentException("остаток не бывает отрицательным: " + stock);
        return store(new Offer(o.id(), o.seller(), o.title(), o.price(), o.currency(), stock, o.delivery(), o.state(),
                o.version() + 1));
    }

    /** Снять предложение с площадки; уже снятое — как есть. Журнал: {@code market-withdraw 501}. */
    public synchronized Offer withdraw(long id) {
        log.add("market-withdraw " + id);
        Offer o = now(id);
        if (o.state() == State.WITHDRAWN) return o;
        return store(new Offer(o.id(), o.seller(), o.title(), o.price(), o.currency(), o.stock(), o.delivery(),
                State.WITHDRAWN, o.version() + 1));
    }

    /** Для проверки: предложение сейчас — без журнала и ворот. */
    public Offer peek(long id) { return now(id); }

    private synchronized Offer now(long id) {
        Offer o = offers.get(id);
        if (o == null) throw new NotFound(NotFound.Kind.OFFER, id);
        return o;
    }

    private Offer active(long id) {
        Offer o = now(id);
        if (o.state() == State.WITHDRAWN) throw new OfferWithdrawn(id);
        return o;
    }

    private Offer store(Offer o) { offers.put(o.id(), o); return o; }

    private static void check(Offer o) {
        if (o.title() == null || o.title().isBlank()) throw new IllegalArgumentException("у предложения нет названия");
        if (o.price() == null || o.price().signum() <= 0) throw new IllegalArgumentException("цена — больше нуля: " + o.price());
        if (o.currency() == null || o.currency().isBlank()) throw new IllegalArgumentException("у цены нет валюты");
        if (o.stock() < 0) throw new IllegalArgumentException("остаток не бывает отрицательным: " + o.stock());
        o.delivery().forEach((city, terms) -> {
            if (terms == null || terms.days() < 0 || terms.cost() == null || terms.cost().signum() < 0) {
                throw new IllegalArgumentException("условия доставки не годятся: " + city);
            }
        });
    }
}
