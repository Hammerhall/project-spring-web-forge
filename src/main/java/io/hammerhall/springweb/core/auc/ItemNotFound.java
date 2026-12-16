package io.hammerhall.springweb.core.auc;

/** Вещи с таким номером в доме нет. */
public final class ItemNotFound extends AuctionRefusal {
    private final long item;
    public ItemNotFound(long item) { super("вещь не найдена: " + item); this.item = item; }
    public long item() { return item; }
}
