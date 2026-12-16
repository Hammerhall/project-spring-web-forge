package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Корзины покупателей. У посетителя сайта — своя корзина ({@link #mine()}): какая, знает ядро, как знает сайт по
 * сессии. Любая правка корзины двигает её {@code version}.
 */
public final class Carts {

    /**
     * Строка корзины: товар, количество, цена с НДС, какой её видел покупатель, когда положил товар, и когда положил
     * ({@code addedAt}); {@code bundle} — код комплекта, из которого строка ({@code null} — товар положен сам по себе).
     */
    public record CartLine(String sku, int quantity, BigDecimal price, Instant addedAt, String bundle) {}

    /**
     * Корзина: покупатель, его город, строки, применённый промокод ({@code null} — нет), способ получения
     * ({@code null} — не выбран), {@code version} — растёт с каждой правкой.
     */
    public record Cart(long id, long customer, String city, List<CartLine> lines, String promo, DeliveryMethod delivery,
                       long version) {
        public Cart { lines = List.copyOf(lines); }

        /** Сумма строк по ценам, с которыми товары лежат в корзине. */
        public BigDecimal total() {
            return lines.stream().map(l -> l.price().multiply(BigDecimal.valueOf(l.quantity())))
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
        }

        Cart with(List<CartLine> newLines, String newPromo, DeliveryMethod newDelivery) {
            return new Cart(id, customer, city, newLines, newPromo, newDelivery, version + 1);
        }
    }

    private final Map<Long, Cart> carts = new ConcurrentHashMap<>();
    private final CallLog log;
    private final PriceBook prices;
    private volatile Long visitor;

    /** {@code prices} — откуда цена новой строки (цена сейчас, с НДС). */
    public Carts(CallLog log, PriceBook prices) { this.log = log; this.prices = prices; }

    /** Для проверки: положить корзину как есть. */
    public Carts put(Cart cart) { carts.put(cart.id(), cart); return this; }

    /** Для проверки: чья корзина у посетителя сайта. */
    public Carts visitor(long cartId) { visitor = cartId; return this; }

    /** Корзина по номеру; нет — {@link NotFound} {@code CART}. Журнал: {@code cart 42}. */
    public Cart cart(long id) {
        log.add("cart " + id);
        return cart0(id);
    }

    /** Корзина посетителя. Журнал: {@code cart-mine}. */
    public Cart mine() {
        log.add("cart-mine");
        return cart0(visitorId());
    }

    /**
     * Сколько штук товара в корзине: строка товара (не из комплекта) получает новое количество (цена и момент — прежние);
     * нет строки — новая по цене сейчас. Количество не больше нуля — {@link IllegalArgumentException}; нет цены — {@link NotFound}
     * {@code PRODUCT}; снят с продажи — {@link ProductDelisted}. Пределов «в одни руки» ядро не проверяет.
     * Журнал: {@code cart-set 42 TV-55 2}.
     */
    public synchronized Cart setItem(long cartId, String sku, int quantity) {
        log.add("cart-set " + cartId + " " + sku + " " + quantity);
        return setItem0(cartId, sku, quantity);
    }

    /** То же для корзины посетителя. Журнал: {@code cart-set-mine TV-55 2}. */
    public synchronized Cart setMine(String sku, int quantity) {
        log.add("cart-set-mine " + sku + " " + quantity);
        return setItem0(visitorId(), sku, quantity);
    }

    /** Убрать товар (все его строки) из корзины; {@code false} — его там не было. Журнал: {@code cart-remove 42 TV-55}. */
    public synchronized boolean removeItem(long cartId, String sku) {
        log.add("cart-remove " + cartId + " " + sku);
        return remove0(cartId, sku);
    }

    /** То же для корзины посетителя. Журнал: {@code cart-remove-mine TV-55}. */
    public synchronized boolean removeMine(String sku) {
        log.add("cart-remove-mine " + sku);
        return remove0(visitorId(), sku);
    }

    /** Способ получения, выбранный в корзине; не выбран — пусто. Журнал: {@code delivery 42}. */
    public Optional<DeliveryMethod> delivery(long cartId) {
        log.add("delivery " + cartId);
        return Optional.ofNullable(cart0(cartId).delivery());
    }

    /** Выбрать способ получения. Журнал: {@code delivery-set 42}. */
    public synchronized Cart setDelivery(long cartId, DeliveryMethod method) {
        log.add("delivery-set " + cartId);
        Cart c = cart0(cartId);
        return save(c.with(c.lines(), c.promo(), method));
    }

    /** Без журнала — для служб ядра. */
    Cart cart0(long id) {
        Cart c = carts.get(id);
        if (c == null) throw new NotFound(NotFound.Kind.CART, id);
        return c;
    }

    synchronized Cart save(Cart c) { carts.put(c.id(), c); return c; }

    private long visitorId() {
        Long v = visitor;
        if (v == null) throw new IllegalStateException("у посетителя нет корзины");
        return v;
    }

    private Cart setItem0(long cartId, String sku, int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("количество — от одной штуки: " + quantity);
        Cart c = cart0(cartId);
        List<CartLine> lines = new ArrayList<>(c.lines());
        int at = -1;
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).sku().equals(sku) && lines.get(i).bundle() == null) at = i;
        if (at >= 0) {
            CartLine old = lines.get(at);
            lines.set(at, new CartLine(sku, quantity, old.price(), old.addedAt(), null));
        } else {
            Instant now = prices.now();
            lines.add(new CartLine(sku, quantity, prices.quote(sku, now).gross(), now, null));
        }
        return save(c.with(lines, c.promo(), c.delivery()));
    }

    private boolean remove0(long cartId, String sku) {
        Cart c = cart0(cartId);
        List<CartLine> lines = c.lines().stream().filter(l -> !l.sku().equals(sku)).toList();
        if (lines.size() == c.lines().size()) return false;
        save(c.with(lines, c.promo(), c.delivery()));
        return true;
    }
}
