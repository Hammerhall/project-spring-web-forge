package io.hammerhall.springweb.core.auc;

/** Ставка не выше текущей цены (или ниже старта, если ставок не было); {@code price} — текущая цена или старт. */
public final class BidTooLow extends AuctionRefusal {
    private final Money price;
    public BidTooLow(Money price) { super("ставка не выше текущей цены " + price); this.price = price; }
    public Money price() { return price; }
}
