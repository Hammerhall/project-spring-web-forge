package io.hammerhall.springweb.core.auc;

/** У свидетельства этой вещи нет такого формата. */
public final class FormatNotAvailable extends AuctionRefusal {
    private final long item;
    private final String type;
    public FormatNotAvailable(long item, String type) { super("у свидетельства вещи " + item + " нет формата " + type); this.item = item; this.type = type; }
    public long item() { return item; }
    public String type() { return type; }
}
