package io.hammerhall.springweb.core.sto;

import java.util.Objects;

/**
 * Остаток товара у магазина-партнёра в другом городе: код товара, город, сколько штук в наличии и фраза для покупателя
 * на его языке.
 */
public record NeighbourStock(String sku, String city, int available, String message) {
    public NeighbourStock {
        Objects.requireNonNull(sku, "sku");
        if (available < 0) throw new IllegalArgumentException("остаток не бывает отрицательным: " + available);
    }
}
