package io.hammerhall.springweb.core.sto;

/** Корзину просили оформить в версии {@code seen}, а она уже ушла вперёд: её версия сейчас — {@code now}. */
public final class CartMoved extends ShopRefusal {
    private final long cart;
    private final long seen;
    private final long now;

    public CartMoved(long cart, long seen, long now) {
        super("корзина " + cart + " изменилась: версия была " + seen + ", стала " + now);
        this.cart = cart; this.seen = seen; this.now = now;
    }

    public long cart() { return cart; }
    public long seen() { return seen; }
    public long now() { return now; }
}
