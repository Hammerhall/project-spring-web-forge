package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Три службы, из ответов которых собирают карточку товара: цена, остаток в городе и день доставки. Службы друг о друге
 * не знают, и каждая отвечает не сразу — сколько она думает, решают её ворота ({@link Gate}). В журнал пишут сами
 * {@link PriceBook}, {@link Stock} и {@link CourierDelivery}.
 */
public final class CardServices {
    private final Gate gate;
    private final PriceBook prices;
    private final Stock stock;
    private final CourierDelivery courier;

    public CardServices(Gate gate, PriceBook prices, Stock stock, CourierDelivery courier) {
        this.gate = gate;
        this.prices = prices;
        this.stock = stock;
        this.courier = courier;
    }

    /** Цена товара с НДС сейчас. Ворота — {@code price}. Журнал: {@code price TV-55}. */
    public BigDecimal price(String sku) {
        gate.pass("price");
        return prices.current(sku).gross();
    }

    /** Сколько штук товара на складах города. Ворота — {@code stock}. Журнал: {@code in-city Казань TV-55}. */
    public int inStock(String sku, String city) {
        gate.pass("stock");
        return stock.inCity(city, sku);
    }

    /** Когда курьер привезёт товар в город. Ворота — {@code delivery}. Журнал: {@code promise TV-55 Казань}. */
    public LocalDate deliverOn(String sku, String city) {
        gate.pass("delivery");
        return courier.promise(sku, city, null).deliverOn();
    }
}
