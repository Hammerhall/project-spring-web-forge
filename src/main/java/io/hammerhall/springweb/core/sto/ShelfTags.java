package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Электронные ценники на полках: что показывает ценник товара и когда его обновили. */
public final class ShelfTags {

    /**
     * Ценник.
     *
     * @param sku       артикул
     * @param price     цена
     * @param updatedAt когда цену на ценнике обновили
     */
    public record Tag(String sku, BigDecimal price, Instant updatedAt) {}

    private final Map<String, Tag> tags = new ConcurrentHashMap<>();
    private final CallLog log;

    public ShelfTags(CallLog log) { this.log = log; }

    /** Для проверки: повесить ценник. */
    public ShelfTags put(Tag tag) {
        tags.put(tag.sku(), tag);
        return this;
    }

    /** Ценник товара; нет такого — {@link NotFound}. Журнал: {@code shelf-tag <артикул>}. */
    public Tag tag(String sku) {
        log.add("shelf-tag " + sku);
        Tag tag = tags.get(sku);
        if (tag == null) {
            throw new NotFound(NotFound.Kind.PRODUCT, sku);
        }
        return tag;
    }
}
