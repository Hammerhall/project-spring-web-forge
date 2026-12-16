package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Аукционист: слова в начале и в конце вечера и книга аукциониста на торги. */
public final class Auctioneer {

    /**
     * Строка книги аукциониста — для показа как есть: лот, название, старт и резерв строками «45000.00» (резерва
     * нет — {@code null}), заочные поручения — суммы строками по убыванию.
     */
    public record BookLine(int lot, String title, String start, String reserve, List<String> absentee) {}

    private final Map<String, List<BookLine>> books = new ConcurrentHashMap<>();
    private volatile String opening = "";
    private volatile String closing = "";
    private final CallLog log;

    public Auctioneer(CallLog log) { this.log = log; }

    /** Для проверки: слова аукциониста. */
    public Auctioneer words(String opening, String closing) { this.opening = opening; this.closing = closing; return this; }

    /** Для проверки: книга на торги — строки в порядке лотов. */
    public Auctioneer putBook(String sale, List<BookLine> lines) { books.put(sale, List.copyOf(lines)); return this; }

    /** Слова в начале вечера. */
    public String opening() {
        log.add("opening");
        return opening;
    }

    /** Слова в конце вечера. */
    public String closing() {
        log.add("closing");
        return closing;
    }

    /** Книга аукциониста на торги: лоты по порядку. Нет книги на эти торги — {@link SaleNotFound}. */
    public List<BookLine> book(String sale) {
        log.add("book " + sale);
        List<BookLine> lines = books.get(sale);
        if (lines == null) throw new SaleNotFound(sale);
        return lines;
    }
}
