package io.hammerhall.springweb.core.sto;

/** Приём заказов перегружен и заказ не взял: в магазине ничего не изменилось. */
public final class IntakeBusy extends ShopRefusal {
    private final long cart;

    public IntakeBusy(long cart) {
        super("приём заказов перегружен, корзина " + cart + " не оформлена");
        this.cart = cart;
    }

    public long cart() { return cart; }
}
