package io.hammerhall.springweb.core.auc;

/** Регистрация на торги закрыта: торги начались, перенесены или отменены. */
public final class RegistrationClosed extends AuctionRefusal {
    private final String sale;
    public RegistrationClosed(String sale) { super("регистрация закрыта: " + sale); this.sale = sale; }
    public String sale() { return sale; }
}
