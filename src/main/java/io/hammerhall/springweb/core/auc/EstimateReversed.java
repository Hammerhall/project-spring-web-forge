package io.hammerhall.springweb.core.auc;

/** Вилка эстимейта перевёрнута: нижняя граница выше верхней. */
public final class EstimateReversed extends AuctionRefusal {
    private final int lot;
    private final Money low;
    private final Money high;
    public EstimateReversed(int lot, Money low, Money high) { super("эстимейт лота " + lot + " перевёрнут: " + low + " > " + high); this.lot = lot; this.low = low; this.high = high; }
    public int lot() { return lot; }
    public Money low() { return low; }
    public Money high() { return high; }
}
