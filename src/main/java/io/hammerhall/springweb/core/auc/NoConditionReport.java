package io.hammerhall.springweb.core.auc;

/** Отчёта о сохранности лота ещё нет. */
public final class NoConditionReport extends AuctionRefusal {
    private final int lot;
    public NoConditionReport(int lot) { super("нет отчёта о сохранности: лот " + lot); this.lot = lot; }
    public int lot() { return lot; }
}
