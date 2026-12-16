package io.hammerhall.springweb.core.sto;

/** Распродажа уже закончилась. */
public final class FlashSaleOver extends ShopRefusal {
    private final long sale;
    private final java.time.Instant endedAt;

    public FlashSaleOver(long sale, java.time.Instant endedAt) {
        super("распродажа " + sale + " закончилась " + endedAt);
        this.sale = sale; this.endedAt = endedAt;
    }

    public long sale() { return sale; }
    public java.time.Instant endedAt() { return endedAt; }
}
