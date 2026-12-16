package io.hammerhall.springweb.core.sto;

/** Срок промокода истёк. */
public final class PromoExpired extends ShopRefusal {
    private final String code;
    private final java.time.Instant expiredAt;

    public PromoExpired(String code, java.time.Instant expiredAt) {
        super("промокод " + code + " истёк " + expiredAt);
        this.code = code; this.expiredAt = expiredAt;
    }

    public String code() { return code; }
    public java.time.Instant expiredAt() { return expiredAt; }
}
