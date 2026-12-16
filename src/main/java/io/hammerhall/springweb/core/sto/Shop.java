package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;

/**
 * Все службы магазина, собранные вместе на одном журнале и одних часах: оформление заказа видит те же корзины,
 * цены, остатки и пункты выдачи, что и остальные службы. Удобство для проверки: в контекст кладут сами службы.
 * Службы с задержкой или паузой ({@link CashRegister}, {@link Pause}) проверка собирает сама.
 */
public final class Shop {
    private final Store store;
    private final CategoryTree categories;
    private final Brands brands;
    private final Catalog catalog;
    private final Assortment assortment;
    private final PriceBook prices;
    private final Stock stock;
    private final PickupPoints points;
    private final Carts carts;
    private final Promotions promotions;
    private final Orders orders;
    private final Payments payments;
    private final Returns returns;
    private final Warranty warranty;
    private final GiftCards giftCards;
    private final TradeIn tradeIn;
    private final Markdowns markdowns;
    private final Repricing repricing;
    private final Manuals manuals;
    private final Recommendations recommendations;
    private final FlashSales flashSales;
    private final PriceAlerts priceAlerts;
    private final Customers customers;
    private final Reviews reviews;
    private final Questions questions;
    private final SellerOrders sellerOrders;
    private final Offers offers;
    private final CourierDelivery courier;
    private final OrderEvents orderEvents;
    private final Tracking tracking;
    private final Preorders preorders;

    /** НДС — {@link VatSchedule#russia()}. */
    public Shop(CallLog log, Clock clock) { this(log, clock, VatSchedule.russia()); }

    public Shop(CallLog log, Clock clock, VatSchedule vat) {
        store = new Store(log, clock);
        categories = new CategoryTree(log);
        brands = new Brands(log);
        catalog = new Catalog(log);
        assortment = new Assortment(log);
        prices = new PriceBook(log, clock, vat);
        stock = new Stock(log);
        points = new PickupPoints(log);
        carts = new Carts(log, prices);
        promotions = new Promotions(log, clock, carts);
        orders = new Orders(log, clock, carts, prices, stock, points, store, promotions);
        payments = new Payments(log, clock);
        returns = new Returns(log, clock);
        warranty = new Warranty(log);
        giftCards = new GiftCards(log, clock);
        tradeIn = new TradeIn(log, clock);
        markdowns = new Markdowns(log, clock);
        repricing = new Repricing(log, clock);
        manuals = new Manuals(log);
        recommendations = new Recommendations(log);
        flashSales = new FlashSales(log, clock);
        priceAlerts = new PriceAlerts(log, clock);
        customers = new Customers(log, clock);
        reviews = new Reviews(log, clock);
        questions = new Questions(log);
        sellerOrders = new SellerOrders(log);
        offers = new Offers(log);
        courier = new CourierDelivery(log, clock);
        orderEvents = new OrderEvents(log, clock);
        tracking = new Tracking(log, clock);
        preorders = new Preorders(log, clock);
    }

    public Store store() { return store; }
    public CategoryTree categories() { return categories; }
    public Brands brands() { return brands; }
    public Catalog catalog() { return catalog; }
    public Assortment assortment() { return assortment; }
    public PriceBook prices() { return prices; }
    public Stock stock() { return stock; }
    public PickupPoints points() { return points; }
    public Carts carts() { return carts; }
    public Promotions promotions() { return promotions; }
    public Orders orders() { return orders; }
    public Payments payments() { return payments; }
    public Returns returns() { return returns; }
    public Warranty warranty() { return warranty; }
    public GiftCards giftCards() { return giftCards; }
    public TradeIn tradeIn() { return tradeIn; }
    public Markdowns markdowns() { return markdowns; }
    public Repricing repricing() { return repricing; }
    public Manuals manuals() { return manuals; }
    public Recommendations recommendations() { return recommendations; }
    public FlashSales flashSales() { return flashSales; }
    public PriceAlerts priceAlerts() { return priceAlerts; }
    public Customers customers() { return customers; }
    public Reviews reviews() { return reviews; }
    public Questions questions() { return questions; }
    public SellerOrders sellerOrders() { return sellerOrders; }
    public Offers offers() { return offers; }
    public CourierDelivery courier() { return courier; }
    public OrderEvents orderEvents() { return orderEvents; }
    public Tracking tracking() { return tracking; }
    public Preorders preorders() { return preorders; }
}
