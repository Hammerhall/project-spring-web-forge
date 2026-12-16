package io.hammerhall.springweb.core.auc;

/** Расчёт в этом состоянии менять нельзя: утверждать можно только черновик, править и выплачивать — не выплаченный. */
public final class SettlementLocked extends AuctionRefusal {
    private final long settlement;
    private final Settlements.Status status;
    public SettlementLocked(long settlement, Settlements.Status status) { super("расчёт " + settlement + " уже " + status); this.settlement = settlement; this.status = status; }
    public long settlement() { return settlement; }
    public Settlements.Status status() { return status; }
}
