package io.hammerhall.springweb.core.auc;

/** По вещи расчёта нет: она не продана или торги не закрыты. */
public final class ItemNotSettled extends AuctionRefusal {
    private final long item;
    public ItemNotSettled(long item) { super("по вещи нет расчёта: " + item); this.item = item; }
    public long item() { return item; }
}
