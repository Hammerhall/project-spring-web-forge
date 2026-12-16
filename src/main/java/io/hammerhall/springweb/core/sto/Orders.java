package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Заказы магазина: оформление (из корзины или из списка товаров), статусы, отмена, статус оплаты, гарантийный
 * талон. Цены в заказе — цены ядра на момент оформления, ставка НДС — тоже на этот момент.
 */
public final class Orders {

    /** Строка заказа: товар, количество, цена за штуку с НДС, продавец. */
    public record OrderLine(String sku, int quantity, BigDecimal price, String seller) {}

    /**
     * Заказ. {@code number} — номер для покупателя ({@code KR-100001}); {@code discount} — скидка по промокоду;
     * {@code total} — к оплате; {@code vatRate} и {@code vat} — ставка (доля) и НДС в сумме; {@code payment} — статус
     * оплаты строкой (у нового заказа — {@code unpaid}); {@code version} растёт с каждым изменением.
     */
    public record Order(long id, String number, long customer, OrderStatus status, List<OrderLine> lines,
                        BigDecimal discount, BigDecimal total, BigDecimal vatRate, BigDecimal vat, String promo,
                        DeliveryMethod delivery, String payment, Instant placedAt, long version) {
        public Order { lines = List.copyOf(lines); }

        Order with(OrderStatus newStatus, String newPayment) {
            return new Order(id, number, customer, newStatus, lines, discount, total, vatRate, vat, promo, delivery,
                    newPayment, placedAt, version + 1);
        }
    }

    /** Заказ списком товаров: покупатель, товары, пункт выдачи ({@code null} — без пункта), промокод ({@code null} — без). */
    public record OrderForm(long customer, List<Item> items, String pickupPoint, String promo) {
        public OrderForm { items = List.copyOf(items); }
    }

    /** Товар и количество. */
    public record Item(String sku, int quantity) {}

    /** Продавец по умолчанию — сам магазин. */
    public static final String SHOP_SELLER = "kremen";

    private final Map<Long, Order> orders = new ConcurrentHashMap<>();
    private final Map<String, String> declined = new ConcurrentHashMap<>();
    private final Map<String, byte[]> talons = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(100_001);
    private final CallLog log;
    private final Clock clock;
    private final Carts carts;
    private final PriceBook prices;
    private final Stock stock;
    private final PickupPoints points;
    private final Store store;
    private final Promotions promotions;

    public Orders(CallLog log, Clock clock, Carts carts, PriceBook prices, Stock stock, PickupPoints points, Store store,
                  Promotions promotions) {
        this.log = log; this.clock = clock; this.carts = carts; this.prices = prices; this.stock = stock;
        this.points = points; this.store = store; this.promotions = promotions;
    }

    /** Для проверки: положить заказ как есть. */
    public Orders put(Order order) { orders.put(order.id(), order); return this; }

    /** Для проверки: банк отклонит оплату этим платёжным токеном с такой причиной. */
    public Orders decline(String paymentToken, String reason) { declined.put(paymentToken, reason); return this; }

    /** Для проверки: гарантийный талон заказа (PDF). */
    public Orders putTalon(String number, byte[] pdf) { talons.put(number, pdf.clone()); return this; }

    /** Заказ по номеру в базе; нет — {@link NotFound} {@code ORDER}. Журнал: {@code order 100001}. */
    public Order order(long id) {
        log.add("order " + id);
        return order0(id);
    }

    /** Заказ по номеру для покупателя ({@code KR-100001}); нет — {@link NotFound} {@code ORDER}. Журнал: {@code order-number KR-100001}. */
    public Order byNumber(String number) {
        log.add("order-number " + number);
        return orders.values().stream().filter(o -> o.number().equals(number)).findFirst()
                .orElseThrow(() -> new NotFound(NotFound.Kind.ORDER, number));
    }

    /**
     * Оформить заказ списком товаров. Цены — ядра, сейчас; продавец — {@link #SHOP_SELLER}; статус — {@code NEW},
     * оплата — {@code unpaid}. Пустой список или количество не больше нуля — {@link IllegalArgumentException}; нет цены
     * — {@link NotFound} {@code PRODUCT}; снят с продажи — {@link ProductDelisted}; нет промокода — {@link NotFound}
     * {@code PROMO_CODE} (сроков акции этот метод не смотрит); нет пункта — {@link NotFound} {@code PICKUP_POINT};
     * пункт закрыт — {@link PickupPointClosed}. Каждый вызов — новый заказ. Журнал: {@code place 7 3}
     * (покупатель, строк).
     */
    public Order place(OrderForm form) {
        log.add("place " + form.customer() + " " + form.items().size());
        if (form.items().isEmpty()) throw new IllegalArgumentException("в заказе нет товаров");
        Instant now = clock.instant();
        List<OrderLine> lines = new ArrayList<>();
        for (Item item : form.items()) {
            if (item.quantity() <= 0) throw new IllegalArgumentException("количество — от одной штуки: " + item);
            lines.add(new OrderLine(item.sku(), item.quantity(), prices.quote(item.sku(), now).gross(), SHOP_SELLER));
        }
        Promotions.Promotion promo = form.promo() == null ? null : promotions.byCode0(form.promo());
        DeliveryMethod delivery = null;
        if (form.pickupPoint() != null) {
            if (points.point0(form.pickupPoint()).closed()) throw new PickupPointClosed(form.pickupPoint());
            delivery = new DeliveryMethod.Pickup(form.pickupPoint());
        }
        return create(form.customer(), lines, promo, delivery, null, now);
    }

    /**
     * Оформить заказ из корзины. Проверки по порядку: нет корзины — {@link NotFound} {@code CART}; пустая —
     * {@link EmptyCart}; товара не хватает в наличии по всей сети — {@link OutOfStock}; снят с продажи —
     * {@link ProductDelisted}; магазин сменил цену (без НДС) с тех пор, как товар положили в корзину,
     * — {@link PriceChanged} (в нём — цена из корзины и цена сейчас с НДС; смена ставки НДС ценой магазина не
     * считается, строка без {@code addedAt} или без цены на тот момент не сверяется); курьер не возит в город —
     * {@link NoDelivery}; пункт выдачи закрыт — {@link PickupPointClosed}; банк отклонил токен —
     * {@link PaymentDeclined}. С токеном заказ сразу оплачен ({@code PAID}, {@code paid}), без токена ({@code null}) —
     * {@code NEW}, {@code unpaid}. Цены и НДС — на момент оформления по часам ядра; корзина после оформления
     * пустеет. Журнал: {@code checkout 42}.
     */
    public Order checkout(long cartId, String paymentToken) {
        log.add("checkout " + cartId);
        synchronized (carts) {
            Carts.Cart cart = carts.cart0(cartId);
            if (cart.lines().isEmpty()) throw new EmptyCart(cartId);
            Map<String, Integer> wanted = new LinkedHashMap<>();
            for (Carts.CartLine l : cart.lines()) wanted.merge(l.sku(), l.quantity(), Integer::sum);
            for (var e : wanted.entrySet()) {
                int available = stock.availableEverywhere(e.getKey());
                if (available < e.getValue()) throw new OutOfStock(e.getKey(), null, e.getValue(), available);
            }
            Instant now = clock.instant();
            List<OrderLine> lines = new ArrayList<>();
            for (Carts.CartLine l : cart.lines()) {
                PriceBook.PriceQuote current = prices.quote(l.sku(), now);
                BigDecimal then = l.addedAt() == null ? null : netAt(l.sku(), l.addedAt());
                if (then != null && then.compareTo(current.net()) != 0) throw new PriceChanged(l.sku(), l.price(), current.gross());
                lines.add(new OrderLine(l.sku(), l.quantity(), current.gross(), SHOP_SELLER));
            }
            switch (cart.delivery()) {
                case DeliveryMethod.Courier c -> {
                    Store.City city;
                    try {
                        city = store.city0(c.city());
                    } catch (NotFound e) {
                        throw new NoDelivery(c.city());
                    }
                    if (!city.courier()) throw new NoDelivery(c.city());
                }
                case DeliveryMethod.Pickup p -> {
                    if (points.point0(p.point()).closed()) throw new PickupPointClosed(p.point());
                }
                case DeliveryMethod.Locker ignored -> { }
                case null -> { }
            }
            if (paymentToken != null && declined.containsKey(paymentToken)) throw new PaymentDeclined(declined.get(paymentToken));
            Promotions.Promotion promo = cart.promo() == null ? null : promotions.byCode0(cart.promo());
            Order order = create(cart.customer(), lines, promo, cart.delivery(), paymentToken, now);
            carts.save(cart.with(List.of(), null, cart.delivery()));
            return order;
        }
    }

    /** Отменить заказ — без проверки статуса. Журнал: {@code cancel 100001}. */
    public Order cancel(long id) {
        log.add("cancel " + id);
        return update(id, o -> o.with(OrderStatus.CANCELLED, o.payment()));
    }

    /** Перевести заказ в статус — без проверок (так двигают заказ склад и курьер). Журнал: {@code order-status 100001 COURIER}. */
    public Order move(long id, OrderStatus status) {
        log.add("order-status " + id + " " + status);
        return update(id, o -> o.with(status, o.payment()));
    }

    /** Записать статус оплаты заказа строкой ({@code paid}, {@code refunded}, …) — без проверок. Журнал: {@code payment-status 100001 paid}. */
    public Order setPaymentStatus(long id, String payment) {
        log.add("payment-status " + id + " " + payment);
        return update(id, o -> o.with(o.status(), payment));
    }

    /** Гарантийный талон заказа (PDF, байты); нет — {@link NotFound} {@code ORDER}. Журнал: {@code talon KR-100001}. */
    public byte[] talon(String number) {
        log.add("talon " + number);
        byte[] pdf = number == null ? null : talons.get(number);
        if (pdf == null) throw new NotFound(NotFound.Kind.ORDER, number);
        return pdf.clone();
    }

    private BigDecimal netAt(String sku, Instant moment) {
        try {
            return prices.quote(sku, moment).net();
        } catch (NotFound e) {
            return null;   // цены на тот момент не было — сверять не с чем
        }
    }

    private Order order0(long id) {
        Order o = orders.get(id);
        if (o == null) throw new NotFound(NotFound.Kind.ORDER, id);
        return o;
    }

    private synchronized Order update(long id, java.util.function.UnaryOperator<Order> change) {
        Order next = change.apply(order0(id));
        orders.put(id, next);
        return next;
    }

    private Order create(long customer, List<OrderLine> lines, Promotions.Promotion promo, DeliveryMethod delivery,
                         String paymentToken, Instant now) {
        BigDecimal subtotal = lines.stream().map(l -> l.price().multiply(BigDecimal.valueOf(l.quantity())))
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        BigDecimal discount = promo == null ? new BigDecimal("0.00")
                : subtotal.multiply(BigDecimal.valueOf(promo.discount())).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.subtract(discount);
        BigDecimal rate = prices.vat().rateAt(now);
        BigDecimal vat = total.multiply(rate).divide(BigDecimal.ONE.add(rate), 2, RoundingMode.HALF_UP);
        long id = ids.getAndIncrement();
        boolean paid = paymentToken != null;
        Order order = new Order(id, "KR-" + id, customer, paid ? OrderStatus.PAID : OrderStatus.NEW, lines, discount, total,
                rate, vat, promo == null ? null : promo.code(), delivery, paid ? "paid" : "unpaid", now, 1);
        orders.put(id, order);
        return order;
    }
}
