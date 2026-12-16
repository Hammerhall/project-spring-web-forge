package io.hammerhall.springweb.core.sto;

/** В корзине нет ни одной строки. */
public final class EmptyCart extends ShopRefusal {
    private final long cart;

    public EmptyCart(long cart) {
        super("корзина пуста: " + cart);
        this.cart = cart;
    }

    public long cart() { return cart; }
}
