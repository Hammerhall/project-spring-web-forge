package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * История ставок клиентов за годы. Отдаётся курсором ({@link RowCursor}): строка за строкой, каждая — через задержку
 * {@link Gate}, чтобы проверка видела, читается ли история по мере отправки. Проверка может включить сбой ядра
 * посреди чтения ({@link #failAfter}).
 */
public final class BidHistory {

    /** Ставка в истории: торги, лот, сумма, откуда ({@code floor}, {@code online}, {@code phone}, {@code absentee}). */
    public record PastBid(long id, long client, String sale, int lot, Money amount, String channel, Instant at) {}

    private final List<PastBid> bids = new CopyOnWriteArrayList<>();
    private final RowCursor.Stats cursors = new RowCursor.Stats();
    private volatile long failAfter = -1;
    private final CallLog log;
    private final Gate gate;

    public BidHistory(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: положить ставки. */
    public BidHistory put(PastBid... more) { bids.addAll(List.of(more)); return this; }

    /** Для проверки: после скольких строк курсор сбоит ({@link IllegalStateException}); отрицательное — не сбоит. */
    public BidHistory failAfter(long rows) { this.failAfter = rows; return this; }

    /** Для проверки: сколько курсоров открыто сейчас. */
    public int openCursors() { return cursors.open(); }

    /** Для проверки: сколько строк прочитано всеми курсорами. */
    public long rowsRead() { return cursors.rows(); }

    /** История ставок клиента по времени — курсором. Закрыть курсор — «history-close {client}» в журнале. */
    public RowCursor<PastBid> history(long client) {
        log.add("history " + client);
        List<PastBid> own = bids.stream().filter(b -> b.client() == client)
                .sorted(Comparator.comparing(PastBid::at).thenComparingLong(PastBid::id)).toList();
        return new RowCursor<>(own, cursors, gate, failAfter, log, "history-close " + client);
    }
}
