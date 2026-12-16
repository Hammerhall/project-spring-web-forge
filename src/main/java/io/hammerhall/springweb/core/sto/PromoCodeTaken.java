package io.hammerhall.springweb.core.sto;

/** Код акции уже занят другой акцией. */
public final class PromoCodeTaken extends ShopRefusal {
    private final String code;

    public PromoCodeTaken(String code) {
        super("код акции занят: " + code);
        this.code = code;
    }

    public String code() { return code; }
}
