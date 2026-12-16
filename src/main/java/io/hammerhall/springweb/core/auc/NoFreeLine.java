package io.hammerhall.springweb.core.auc;

/** Свободных телефонных линий на лот нет. */
public final class NoFreeLine extends AuctionRefusal {
    private final int lot;
    public NoFreeLine(int lot) { super("нет свободной линии на лот " + lot); this.lot = lot; }
    public int lot() { return lot; }
}
