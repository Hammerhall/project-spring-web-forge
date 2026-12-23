package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Служба цен прилавка: по коду товара — ценник, каким его видит покупатель. Цены в неё кладут снаружи. */
public final class PriceDesk {

    /** Ценник: товар, цена с НДС и вид цены («акция», «обычная»). */
    public record PriceTag(String sku, BigDecimal price, String label) {}

    private final Map<String, PriceTag> tags = new ConcurrentHashMap<>();
    private final CallLog log;

    /** Служба со своим журналом обращений — когда журнал никому не нужен. */
    public PriceDesk() { this(new CallLog()); }

    public PriceDesk(CallLog log) { this.log = log; }

    /** Положить ценник товара; прежний заменяется. В журнал не пишет. */
    public PriceDesk put(String sku, BigDecimal price, String label) {
        tags.put(sku, new PriceTag(sku, price, label));
        return this;
    }

    /** Ценник товара; нет такого — {@link NotFound} {@code PRODUCT}. Журнал: {@code desk-price TV-55}. */
    public PriceTag price(String sku) {
        log.add("desk-price " + sku);
        PriceTag tag = tags.get(sku);
        if (tag == null) throw new NotFound(NotFound.Kind.PRODUCT, sku);
        return tag;
    }
}
