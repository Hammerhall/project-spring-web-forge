package io.hammerhall.springweb.core.auc;

/** Снимка лота нет. */
public final class PhotoNotFound extends AuctionRefusal {
    private final int lot;
    public PhotoNotFound(int lot) { super("нет снимка лота " + lot); this.lot = lot; }
    public int lot() { return lot; }
}
