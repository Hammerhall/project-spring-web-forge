package io.hammerhall.springweb.core.auc;

/** Паддл с таким номером не выдан ({@code sale} — торги, где искали; {@code null} — по всему дому). */
public final class PaddleNotFound extends AuctionRefusal {
    private final String sale;
    private final int paddle;
    public PaddleNotFound(String sale, int paddle) { super("паддл не выдан: " + paddle + (sale == null ? "" : " на торгах " + sale)); this.sale = sale; this.paddle = paddle; }
    public String sale() { return sale; }
    public int paddle() { return paddle; }
}
