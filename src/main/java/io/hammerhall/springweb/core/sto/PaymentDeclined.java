package io.hammerhall.springweb.core.sto;

/** Банк отклонил оплату. {@code reason} — причина от банка. */
public final class PaymentDeclined extends ShopRefusal {
    private final String reason;

    public PaymentDeclined(String reason) {
        super("оплата отклонена: " + reason);
        this.reason = reason;
    }

    public String reason() { return reason; }
}
