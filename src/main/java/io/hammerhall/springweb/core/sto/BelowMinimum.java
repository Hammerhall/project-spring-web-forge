package io.hammerhall.springweb.core.sto;

/** Сумма корзины ниже порога промокода. */
public final class BelowMinimum extends ShopRefusal {
    private final String code;
    private final java.math.BigDecimal minimum;
    private final java.math.BigDecimal total;

    public BelowMinimum(String code, java.math.BigDecimal minimum, java.math.BigDecimal total) {
        super("для промокода " + code + " нужна сумма от " + minimum + ", в корзине " + total);
        this.code = code; this.minimum = minimum; this.total = total;
    }

    public String code() { return code; }
    public java.math.BigDecimal minimum() { return minimum; }
    public java.math.BigDecimal total() { return total; }
}
