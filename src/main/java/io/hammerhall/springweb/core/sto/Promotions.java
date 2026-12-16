package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Акции и промокоды. У акции два вида сроков: {@code expiresAt} — точный момент, когда код перестаёт действовать
 * (коды из рассылки), и календарные дни {@code startsOn}–{@code endsOn} (акции на дни).
 */
public final class Promotions {

    /**
     * Акция: код для корзины, название, скидка в процентах, наименьшая сумма корзины ({@code null} — без порога),
     * момент окончания кода ({@code null} — нет), календарные дни акции ({@code null} — нет), сколько штук акционного
     * товара в одни руки ({@code 0} — без предела), {@code version} — растёт с каждой правкой.
     */
    public record Promotion(long id, String code, String title, int discount, BigDecimal minTotal, Instant expiresAt,
                            LocalDate startsOn, LocalDate endsOn, int perCustomer, long version) {}

    private final Map<Long, Promotion> byId = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(301);
    private final CallLog log;
    private final Clock clock;
    private final Carts carts;

    public Promotions(CallLog log, Clock clock, Carts carts) { this.log = log; this.clock = clock; this.carts = carts; }

    /** Для проверки: положить акцию как есть. */
    public Promotions put(Promotion p) { byId.put(p.id(), p); return this; }

    /** Акция по номеру; нет — {@link NotFound} {@code PROMOTION}. Журнал: {@code promotion 301}. */
    public Promotion promotion(long id) {
        log.add("promotion " + id);
        Promotion p = byId.get(id);
        if (p == null) throw new NotFound(NotFound.Kind.PROMOTION, id);
        return p;
    }

    /** Акция по коду; нет — {@link NotFound} {@code PROMO_CODE}. Журнал: {@code promo NY2026}. */
    public Promotion byCode(String code) {
        log.add("promo " + code);
        return byCode0(code);
    }

    /**
     * Завести акцию: номер и версию 1 даёт ядро ({@code id} и {@code version} черновика не читаются). Код занят —
     * {@link PromoCodeTaken}. Других проверок нет. Журнал: {@code promo-create NY2026}.
     */
    public synchronized Promotion create(Promotion draft) {
        log.add("promo-create " + draft.code());
        taken(draft.code(), -1);
        Promotion p = new Promotion(ids.getAndIncrement(), draft.code(), draft.title(), draft.discount(), draft.minTotal(),
                draft.expiresAt(), draft.startsOn(), draft.endsOn(), draft.perCustomer(), 1);
        byId.put(p.id(), p);
        return p;
    }

    /**
     * Записать акцию целиком поверх прежней с тем же {@code id} — без сверки версий; версия — прежняя плюс один.
     * Нет акции — {@link NotFound} {@code PROMOTION}, код занят другой — {@link PromoCodeTaken}. Журнал:
     * {@code promo-update 301}.
     */
    public synchronized Promotion update(Promotion changed) {
        log.add("promo-update " + changed.id());
        Promotion old = byId.get(changed.id());
        if (old == null) throw new NotFound(NotFound.Kind.PROMOTION, changed.id());
        taken(changed.code(), changed.id());
        Promotion p = new Promotion(old.id(), changed.code(), changed.title(), changed.discount(), changed.minTotal(),
                changed.expiresAt(), changed.startsOn(), changed.endsOn(), changed.perCustomer(), old.version() + 1);
        byId.put(p.id(), p);
        return p;
    }

    /**
     * Применить промокод к корзине. По порядку: нет кода — {@link NotFound} {@code PROMO_CODE}; момент
     * {@code expiresAt} настал — {@link PromoExpired}; к корзине применён другой — {@link OtherPromoApplied} (тот же —
     * корзина как есть); сумма корзины ниже порога — {@link BelowMinimum}. Календарных дней акции
     * ({@code startsOn}/{@code endsOn}) этот метод не смотрит. Журнал: {@code promo-apply 42 NY2026}.
     */
    public synchronized Carts.Cart apply(long cartId, String code) {
        log.add("promo-apply " + cartId + " " + code);
        Promotion p = byCode0(code);
        if (p.expiresAt() != null && !clock.instant().isBefore(p.expiresAt())) throw new PromoExpired(code, p.expiresAt());
        Carts.Cart cart = carts.cart0(cartId);
        if (cart.promo() != null) {
            if (cart.promo().equals(p.code())) return cart;
            throw new OtherPromoApplied(cart.promo());
        }
        if (p.minTotal() != null && cart.total().compareTo(p.minTotal()) < 0) throw new BelowMinimum(code, p.minTotal(), cart.total());
        return carts.save(cart.with(cart.lines(), p.code(), cart.delivery()));
    }

    /** Без журнала — для служб ядра. */
    Promotion byCode0(String code) {
        return byId.values().stream().filter(p -> p.code().equals(code)).findFirst()
                .orElseThrow(() -> new NotFound(NotFound.Kind.PROMO_CODE, code));
    }

    private void taken(String code, long self) {
        if (byId.values().stream().anyMatch(p -> p.code().equals(code) && p.id() != self)) throw new PromoCodeTaken(code);
    }
}
