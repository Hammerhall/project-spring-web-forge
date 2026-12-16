package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Журнал торгов: что случилось в зале и онлайн — по порядку, только дописывается. У каждой записи — номер внутри
 * своих торгов ({@code seq}: 1, 2, 3…), без пропусков. Записи пишут службы зала ({@link SaleRoom}, {@link TimedLots})
 * и проверка ({@link #append}).
 *
 * <p><b>Подписка.</b> {@link #subscribe} — новые записи торгов, {@link #subscribeAll} — новые записи всех торгов.
 * Слушатель зовётся в потоке того, кто записал, по одному разу на запись и подписку; каждая доставка пишется
 * в журнал обращений («journal-deliver …»). Прошлых записей подписка не присылает — их читают {@link #after}.
 * Исключение слушателя не мешает остальным: ядро пишет «journal-error …» и идёт дальше.
 */
public final class SaleJournal {

    public enum Kind {
        /** Лот открыт: {@code amount} — стартовая цена. */
        OPENED,
        /** Ставка: {@code paddle} и {@code amount} — новая текущая цена. */
        BID,
        /** Продление: {@code closesAt} — новый срок лота. */
        EXTENDED,
        /** Удар молотка: продан {@code paddle} за {@code amount}. */
        HAMMER,
        /** Не продан. */
        PASSED,
        /** Снят. */
        WITHDRAWN,
        /** Переоткрыт после спора: новый раунд. */
        REOPENED
    }

    /** Запись журнала. Поля, которых у вида записи нет, — {@code null}. */
    public record Entry(long seq, String sale, int lot, Kind kind, Integer paddle, Money amount, Instant closesAt,
                        Instant at) {}

    /** Подписка; равенство — по самому объекту: две подписки одного слушателя — две записи. */
    private static final class Listener {
        final String sale;
        final Consumer<Entry> consumer;
        Listener(String sale, Consumer<Entry> consumer) { this.sale = sale; this.consumer = consumer; }
    }

    private static final String ALL = "*";

    private final Map<String, List<Entry>> entries = new ConcurrentHashMap<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final RowCursor.Stats cursors = new RowCursor.Stats();
    private final CallLog log;
    private final AuctionClock clock;
    private final Sales sales;

    public SaleJournal(CallLog log, AuctionClock clock, Sales sales) {
        this.log = log; this.clock = clock; this.sales = sales;
    }

    /** Дописать запись (время — по часам дома) и разослать подписчикам. Нет торгов — {@link SaleNotFound}. */
    public Entry append(String sale, int lot, Kind kind, Integer paddle, Money amount, Instant closesAt) {
        log.add("journal-append " + sale + " " + lot + " " + kind);
        sales.find(sale);
        return write(sale, lot, kind, paddle, amount, closesAt);
    }

    /** До {@code limit} записей торгов с номером больше {@code seq}; {@code seq = 0} — с начала. */
    public List<Entry> after(String sale, long seq, int limit) {
        log.add("journal-after " + sale + " " + seq + " " + limit);
        sales.find(sale);
        synchronized (this) {
            List<Entry> all = entries.getOrDefault(sale, List.of());
            int from = (int) Math.min(Math.max(seq, 0), all.size());
            return List.copyOf(all.subList(from, Math.min(all.size(), from + Math.max(limit, 0))));
        }
    }

    /** Номер последней записи торгов; записей нет — 0. Дёшево. */
    public long last(String sale) {
        log.add("journal-last " + sale);
        sales.find(sale);
        synchronized (this) { return entries.getOrDefault(sale, List.of()).size(); }
    }

    /**
     * Все записи торгов курсором — строка за строкой. Курсор закрывать ({@code close()}): закрытие пишется в журнал
     * обращений «journal-cursor-close …». Нет торгов — {@link SaleNotFound} сразу, до курсора.
     */
    public RowCursor<Entry> cursor(String sale) {
        log.add("journal-cursor " + sale);
        sales.find(sale);
        List<Entry> snapshot;
        synchronized (this) { snapshot = List.copyOf(entries.getOrDefault(sale, List.of())); }
        return new RowCursor<>(snapshot, cursors, Gate.OPEN, -1, log, "journal-cursor-close " + sale);
    }

    /** Подписка на новые записи торгов. Нет торгов — {@link SaleNotFound}. */
    public Subscription subscribe(String sale, Consumer<Entry> listener) {
        log.add("journal-subscribe " + sale);
        sales.find(sale);
        return listen(sale, listener);
    }

    /** Подписка на новые записи всех торгов дома. */
    public Subscription subscribeAll(Consumer<Entry> listener) {
        log.add("journal-subscribe " + ALL);
        return listen(ALL, listener);
    }

    /** Для проверки: сколько подписок на торги открыто (без подписок «на все»). */
    public int subscribers(String sale) {
        return (int) listeners.stream().filter(l -> l.sale.equals(sale)).count();
    }

    /** Для проверки: сколько подписок «на все торги» открыто. */
    public int subscribersAll() { return subscribers(ALL); }

    /** Для проверки: сколько курсоров открыто сейчас. */
    public int openCursors() { return cursors.open(); }

    // Для соседних служб ядра — без записи «journal-append» в журнал обращений.

    synchronized Entry write(String sale, int lot, Kind kind, Integer paddle, Money amount, Instant closesAt) {
        List<Entry> own = entries.computeIfAbsent(sale, s -> new ArrayList<>());
        Entry entry = new Entry(own.size() + 1, sale, lot, kind, paddle, amount, closesAt, clock.now());
        own.add(entry);
        for (Listener l : listeners) {
            if (!l.sale.equals(sale) && !l.sale.equals(ALL)) continue;
            log.add("journal-deliver " + sale + " " + entry.seq());
            try {
                l.consumer.accept(entry);
            } catch (RuntimeException e) {
                log.add("journal-error " + sale + " " + entry.seq());
            }
        }
        return entry;
    }

    private Subscription listen(String sale, Consumer<Entry> consumer) {
        Listener own = new Listener(sale, consumer);
        listeners.add(own);
        return () -> {
            if (listeners.remove(own)) log.add("journal-unsubscribe " + sale);
        };
    }
}
