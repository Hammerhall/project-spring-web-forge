package io.hammerhall.springweb.core.auc;

/** Термина в азбуке покупателя нет. */
public final class TermNotFound extends AuctionRefusal {
    private final String word;
    public TermNotFound(String word) { super("термин не найден: " + word); this.word = word; }
    public String word() { return word; }
}
