package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Цены товаров во времени. Магазин хранит цену без НДС с момента {@code from} (акция — тоже такая цена, со своей
 * пометкой); цену с НДС ядро считает на нужный момент по ставке этого момента ({@link VatSchedule}).
 */
public final class PriceBook {

    /**
     * Цена товара в момент {@code at}: без НДС, ставка (доля: {@code 0.22}), сумма НДС и цена с НДС; {@code label} —
     * пометка цены (например, «акция»), {@code null} — обычная цена. НДС = без НДС × ставка, до копеек, половина — вверх.
     */
    public record PriceQuote(String sku, BigDecimal net, BigDecimal vatRate, BigDecimal vat, BigDecimal gross,
                             String label, Instant at) {}

    private record Point(BigDecimal net, String label) {}

    private final Map<String, TreeMap<Instant, Point>> prices = new ConcurrentHashMap<>();
    private final Set<String> delisted = ConcurrentHashMap.newKeySet();
    private final CallLog log;
    private final Clock clock;
    private final VatSchedule vat;

    public PriceBook(CallLog log, Clock clock, VatSchedule vat) { this.log = log; this.clock = clock; this.vat = vat; }

    /** Для проверки: с момента {@code from} цена без НДС — {@code net}. */
    public PriceBook put(String sku, Instant from, BigDecimal net) { return put(sku, from, net, null); }

    /** Для проверки: с момента {@code from} цена без НДС — {@code net} с пометкой (например, «акция»). */
    public synchronized PriceBook put(String sku, Instant from, BigDecimal net, String label) {
        prices.computeIfAbsent(sku, s -> new TreeMap<>()).put(from, new Point(net.setScale(2, RoundingMode.HALF_UP), label));
        return this;
    }

    /** Для проверки: снять товар с продажи (и вернуть). */
    public PriceBook delist(String sku) { delisted.add(sku); return this; }
    public PriceBook relist(String sku) { delisted.remove(sku); return this; }

    /**
     * Цена сейчас — по часам ядра. Нет цены — {@link NotFound} {@code PRODUCT}, снят с продажи —
     * {@link ProductDelisted}. Журнал: {@code price TV-55}.
     */
    public PriceQuote current(String sku) {
        log.add("price " + sku);
        return quote(sku, clock.instant());
    }

    /** Цена в момент {@code moment}; отказы — как у {@link #current}. Журнал: {@code price-at TV-55 2026-01-01T00:00:00Z}. */
    public PriceQuote at(String sku, Instant moment) {
        log.add("price-at " + sku + " " + moment);
        return quote(sku, moment);
    }

    /**
     * Цены нескольких товаров в момент {@code moment} — одним обращением. Каждый товар — один раз, в порядке
     * просьбы; товаров без цены и снятых с продажи в ответе нет. Журнал: {@code prices TV-55,PH-12 <момент>}.
     */
    public Map<String, PriceQuote> at(Collection<String> skus, Instant moment) {
        log.add("prices " + String.join(",", skus) + " " + moment);
        Map<String, PriceQuote> out = new LinkedHashMap<>();
        for (String sku : skus) {
            if (out.containsKey(sku) || delisted.contains(sku) || point(sku, moment) == null) continue;
            out.put(sku, quote(sku, moment));
        }
        return out;
    }

    /** Открытый прайс: цены сейчас всех товаров в продаже, по коду товара. Журнал: {@code price-list}. */
    public List<PriceQuote> all() {
        log.add("price-list");
        Instant now = clock.instant();
        return prices.keySet().stream().sorted()
                .filter(sku -> !delisted.contains(sku) && point(sku, now) != null)
                .map(sku -> quote(sku, now)).toList();
    }

    /** Без журнала — для служб ядра. */
    PriceQuote quote(String sku, Instant moment) {
        if (delisted.contains(sku)) throw new ProductDelisted(sku);
        Point p = point(sku, moment);
        if (p == null) throw new NotFound(NotFound.Kind.PRODUCT, sku);
        BigDecimal rate = vat.rateAt(moment);
        BigDecimal tax = p.net().multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return new PriceQuote(sku, p.net(), rate, tax, p.net().add(tax), p.label(), moment);
    }

    VatSchedule vat() { return vat; }

    Instant now() { return clock.instant(); }

    private synchronized Point point(String sku, Instant moment) {
        TreeMap<Instant, Point> history = prices.get(sku);
        if (history == null) return null;
        var e = history.floorEntry(moment);
        return e == null ? null : e.getValue();
    }
}
