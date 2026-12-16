package io.hammerhall.springweb.core.auc;

/** Записи телефонной линии по лоту нет. */
public final class RecordingNotFound extends AuctionRefusal {
    private final String sale;
    private final int lot;
    public RecordingNotFound(String sale, int lot) { super("нет записи линии: торги " + sale + ", лот " + lot); this.sale = sale; this.lot = lot; }
    public String sale() { return sale; }
    public int lot() { return lot; }
}
