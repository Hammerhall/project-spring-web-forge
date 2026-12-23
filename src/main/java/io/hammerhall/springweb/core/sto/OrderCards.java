package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Карточки заказов: где заказ сейчас, когда его привезут и что с ним уже было. */
public final class OrderCards {

    /**
     * Карточка заказа.
     *
     * @param number    номер для покупателя: {@code KR-100001}
     * @param status    где заказ сейчас
     * @param placedAt  когда оформлен
     * @param deliverOn день доставки; {@code null} — ещё не назначен
     * @param history   что с заказом уже было, по порядку
     */
    public record Card(String number, OrderStatus status, Instant placedAt, LocalDate deliverOn, List<Step> history) {
        public Card { history = List.copyOf(history); }
    }

    /** Заказ перешёл в это состояние, и когда. */
    public record Step(OrderStatus status, Instant at) {}

    private final Map<Long, Card> cards = new ConcurrentHashMap<>();
    private final CallLog log;

    public OrderCards(CallLog log) { this.log = log; }

    /** Для проверки: положить карточку. */
    public OrderCards put(long id, Card card) {
        cards.put(id, card);
        return this;
    }

    /** Карточка заказа; нет такого — {@link NotFound}. Журнал: {@code order-card <id>}. */
    public Card card(long id) {
        log.add("order-card " + id);
        Card card = cards.get(id);
        if (card == null) {
            throw new NotFound(NotFound.Kind.ORDER, id);
        }
        return card;
    }
}
