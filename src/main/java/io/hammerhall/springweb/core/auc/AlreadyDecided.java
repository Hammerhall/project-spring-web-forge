package io.hammerhall.springweb.core.auc;

/** Комитент по этому лоту уже решил; {@code verdict} — его решение. */
public final class AlreadyDecided extends AuctionRefusal {
    private final int lot;
    private final ReserveDesk.Verdict verdict;
    public AlreadyDecided(int lot, ReserveDesk.Verdict verdict) { super("по лоту " + lot + " уже решено: " + verdict); this.lot = lot; this.verdict = verdict; }
    public int lot() { return lot; }
    public ReserveDesk.Verdict verdict() { return verdict; }
}
