package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Ценник, который магазин заказывает в типографии. Как он выглядит в JSON, решает приложение, а не запись.
 *
 * @param sku       код товара
 * @param title     название, как на ценнике
 * @param price     цена с НДС, в рублях с копейками
 * @param validFrom с какого дня ценник действует
 */
public record PriceLabel(String sku, String title, BigDecimal price, LocalDate validFrom) {
    public PriceLabel {
        Objects.requireNonNull(sku, "sku");
        if (price != null && price.signum() <= 0) throw new IllegalArgumentException("цена на ценнике — больше нуля: " + price);
    }
}
