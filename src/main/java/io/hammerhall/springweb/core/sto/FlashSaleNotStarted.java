package io.hammerhall.springweb.core.sto;

/** Распродажа ещё не началась. */
public final class FlashSaleNotStarted extends ShopRefusal {
    private final long sale;
    private final java.time.Instant startsAt;

    public FlashSaleNotStarted(long sale, java.time.Instant startsAt) {
        super("распродажа " + sale + " начнётся " + startsAt);
        this.sale = sale; this.startsAt = startsAt;
    }

    public long sale() { return sale; }
    public java.time.Instant startsAt() { return startsAt; }
}
