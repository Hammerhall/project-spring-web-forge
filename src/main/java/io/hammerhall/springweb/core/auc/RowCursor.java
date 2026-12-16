package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Курсор ядра: строки по одной, как из базы. Читать — {@link #hasNext()}/{@link #next()}, по окончании —
 * {@link #close()} (повторное закрытие ничего не делает; закрытие пишется в журнал обращений один раз).
 * Закрытый курсор строк не даёт. Сбой ядра посреди чтения (если его включила проверка) — {@link IllegalStateException}
 * из {@code next()}; {@code hasNext()} перед сбойной строкой говорит «есть».
 */
public final class RowCursor<T> implements Iterator<T>, AutoCloseable {

    /** Счётчики службы, которая выдаёт курсоры: сколько открыто сейчас и сколько строк прочитано всего. */
    public static final class Stats {
        private final AtomicInteger open = new AtomicInteger();
        private final AtomicLong rows = new AtomicLong();

        public int open() { return open.get(); }
        public long rows() { return rows.get(); }
    }

    private final Iterator<T> rows;
    private final Stats stats;
    private final Gate gate;
    private final long failAt;
    private final CallLog log;
    private final String closeCall;
    private long read;
    private volatile boolean closed;

    /** {@code failAfter} — после скольких строк ядро сбоит; отрицательное — не сбоит. */
    RowCursor(List<T> rows, Stats stats, Gate gate, long failAfter, CallLog log, String closeCall) {
        this.rows = List.copyOf(rows).iterator();
        this.stats = stats; this.gate = gate; this.failAt = failAfter < 0 ? Long.MAX_VALUE : failAfter;
        this.log = log; this.closeCall = closeCall;
        stats.open.incrementAndGet();
    }

    @Override
    public synchronized boolean hasNext() {
        return !closed && (read >= failAt || rows.hasNext());
    }

    @Override
    public T next() {
        if (closed) throw new IllegalStateException("курсор закрыт");
        gate.pass();
        synchronized (this) {
            if (closed) throw new IllegalStateException("курсор закрыт");
            if (read >= failAt) throw new IllegalStateException("сбой ядра при чтении строки " + (read + 1));
            if (!rows.hasNext()) throw new NoSuchElementException();
            read++;
            stats.rows.incrementAndGet();
            return rows.next();
        }
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        stats.open.decrementAndGet();
        log.add(closeCall);
    }

    /** Сколько строк прочитано этим курсором. */
    public synchronized long read() { return read; }

    public boolean isClosed() { return closed; }
}
