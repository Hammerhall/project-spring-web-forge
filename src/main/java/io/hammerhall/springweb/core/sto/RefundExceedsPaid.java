package io.hammerhall.springweb.core.sto;

/** Возврат больше, чем осталось оплаченного. {@code left} — сколько ещё можно вернуть. */
public final class RefundExceedsPaid extends ShopRefusal {
    private final long order;
    private final java.math.BigDecimal left;

    public RefundExceedsPaid(long order, java.math.BigDecimal left) {
        super("по заказу " + order + " можно вернуть не больше " + left);
        this.order = order; this.left = left;
    }

    public long order() { return order; }
    public java.math.BigDecimal left() { return left; }
}
