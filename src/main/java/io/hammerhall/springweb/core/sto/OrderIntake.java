package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Приём заказов из корзин. Цены магазина — без НДС ({@link PriceBook}); ставку и момент заказа называет тот, кто
 * оформляет: приём их не проверяет. НДС — сумма без НДС × ставка, до копеек, половина — вверх.
 */
public final class OrderIntake {

    /** Строка заказа: товар, количество, цена за штуку без НДС. */
    public record Line(String sku, int quantity, BigDecimal net) {}

    /** Во что обойдётся корзина: её версия, сумма без НДС, НДС по названной ставке и всё вместе. */
    public record Bill(long cart, long version, BigDecimal net, BigDecimal vat, BigDecimal total) {}

    /**
     * Принятый заказ: номер, корзина, покупатель, строки, сумма без НДС, ставка (доля: {@code 0.22}), НДС, к оплате,
     * когда создан.
     */
    public record Accepted(String number, long cart, long customer, List<Line> lines, BigDecimal net, BigDecimal vatRate,
                           BigDecimal vat, BigDecimal total, Instant placedAt) {
        public Accepted { lines = List.copyOf(lines); }
    }

    /** Очередь к приёму: сколько корзина ждёт, прежде чем её возьмут, решает проверка. */
    public interface Gate { void pass(); }

    private final List<Accepted> orders = new ArrayList<>();
    private final AtomicLong numbers = new AtomicLong(600_001);
    private final AtomicInteger busy = new AtomicInteger();
    private final CallLog log;
    private final Carts carts;
    private final PriceBook prices;
    private final Gate gate;

    /** Приём без очереди. */
    public OrderIntake(CallLog log, Carts carts, PriceBook prices) { this(log, carts, prices, () -> { }); }

    public OrderIntake(CallLog log, Carts carts, PriceBook prices, Gate gate) {
        this.log = log;
        this.carts = carts;
        this.prices = prices;
        this.gate = gate;
    }

    /** Для проверки: следующие {@code times} вызовов {@link #accept} приём не возьмёт. */
    public OrderIntake busy(int times) { busy.set(times); return this; }

    /** Для проверки: принятые заказы по порядку, без журнала. */
    public List<Accepted> orders() {
        synchronized (orders) {
            return List.copyOf(orders);
        }
    }

    /**
     * Во что обойдётся корзина, какая она сейчас, по ценам магазина сейчас и ставке {@code vatRate}; пустая — нули.
     * Нет корзины — {@link NotFound} {@code CART}. Журнал: {@code bill 42 0.22}.
     */
    public Bill bill(long cartId, BigDecimal vatRate) {
        log.add("bill " + cartId + " " + vatRate);
        Carts.Cart cart = carts.cart0(cartId);
        BigDecimal net = net(lines(cart, prices.now()));
        BigDecimal vat = vat(net, vatRate);
        return new Bill(cartId, cart.version(), net, vat, net.add(vat));
    }

    /**
     * Оформить корзину {@code cartId}, если её версия всё ещё {@code version}: заказ — по ставке {@code vatRate},
     * создан в {@code placedAt}; корзина после этого пустеет, её версия растёт. По порядку: очередь; приём перегружен —
     * {@link IntakeBusy}; нет корзины — {@link NotFound} {@code CART}; версия другая — {@link CartMoved}; в корзине
     * пусто — {@link EmptyCart}. При отказе ничего не меняется. Каждый удачный вызов — новый заказ. Журнал:
     * {@code accept 42 7} (корзина, версия).
     */
    public Accepted accept(long cartId, long version, BigDecimal vatRate, Instant placedAt) {
        log.add("accept " + cartId + " " + version);
        gate.pass();
        if (busy.getAndUpdate(left -> Math.max(0, left - 1)) > 0) throw new IntakeBusy(cartId);
        synchronized (carts) {
            Carts.Cart cart = carts.cart0(cartId);
            if (cart.version() != version) throw new CartMoved(cartId, version, cart.version());
            if (cart.lines().isEmpty()) throw new EmptyCart(cartId);
            List<Line> lines = lines(cart, placedAt);
            BigDecimal net = net(lines);
            BigDecimal vat = vat(net, vatRate);
            Accepted order = new Accepted("KR-" + numbers.getAndIncrement(), cartId, cart.customer(), lines, net, vatRate,
                    vat, net.add(vat), placedAt);
            synchronized (orders) {
                orders.add(order);
            }
            carts.save(cart.with(List.of(), null, cart.delivery()));
            return order;
        }
    }

    private List<Line> lines(Carts.Cart cart, Instant at) {
        return cart.lines().stream().map(l -> new Line(l.sku(), l.quantity(), prices.quote(l.sku(), at).net())).toList();
    }

    private static BigDecimal net(List<Line> lines) {
        return lines.stream().map(l -> l.net().multiply(BigDecimal.valueOf(l.quantity())))
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
    }

    private static BigDecimal vat(BigDecimal net, BigDecimal rate) {
        return net.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
