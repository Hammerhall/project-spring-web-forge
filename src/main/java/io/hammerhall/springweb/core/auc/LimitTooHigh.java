package io.hammerhall.springweb.core.auc;

/** Запрошенный лимит ставок выше того, что дом разрешил клиенту. */
public final class LimitTooHigh extends AuctionRefusal {
    private final Money requested;
    private final Money allowed;
    public LimitTooHigh(Money requested, Money allowed) { super("лимит " + requested + " выше разрешённого " + allowed); this.requested = requested; this.allowed = allowed; }
    public Money requested() { return requested; }
    public Money allowed() { return allowed; }
}
