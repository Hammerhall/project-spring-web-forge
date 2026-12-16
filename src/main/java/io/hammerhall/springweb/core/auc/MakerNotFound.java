package io.hammerhall.springweb.core.auc;

/** Мастера или мануфактуры с таким номером в справочнике нет. */
public final class MakerNotFound extends AuctionRefusal {
    private final long maker;
    public MakerNotFound(long maker) { super("мастер не найден: " + maker); this.maker = maker; }
    public long maker() { return maker; }
}
