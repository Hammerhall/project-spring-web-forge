package io.hammerhall.springweb.core.sto;

/** К корзине уже применён другой промокод. */
public final class OtherPromoApplied extends ShopRefusal {
    private final String applied;

    public OtherPromoApplied(String applied) {
        super("к корзине уже применён промокод " + applied);
        this.applied = applied;
    }

    public String applied() { return applied; }
}
