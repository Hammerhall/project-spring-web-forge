package io.hammerhall.springweb.core;

public final class BelowIncrement extends AuctionRefusal {
    private final Money minimum;
    public BelowIncrement(Money minimum) { super("ставка ниже шага, наименьшая — " + minimum); this.minimum = minimum; }
    public Money minimum() { return minimum; }
}
