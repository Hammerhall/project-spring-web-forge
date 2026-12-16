package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Онлайн-торги с поочерёдным закрытием лотов: у каждого лота свои начало и срок. Ставки, продления и закрытия
 * дописываются в {@link SaleJournal}.
 *
 * <p>Часов ядро не смотрит: ставку принимает, пока лот не закрыт командой {@link #close}, продлевает и закрывает
 * тогда, когда скажут. Правило продления дома — данные ({@link #extensionRule()}), применять его — не ядру.
 */
public final class TimedLots {

    /**
     * Лот онлайн-торгов. {@code current} — текущая цена ({@code null} — ставок не было), {@code leader} — паддл
     * лидера; {@code closed} — закрыт командой {@link #close}; {@code version} растёт на каждое изменение.
     */
    public record TimedLot(String sale, int number, String title, Money start, Money current, Integer leader,
                           Instant opensAt, Instant closesAt, boolean closed, long version) {

        /** Лот без ставок, открыт с {@code opensAt} до {@code closesAt}; версия 1. */
        public static TimedLot of(String sale, int number, String title, Money start, Instant opensAt, Instant closesAt) {
            return new TimedLot(sale, number, title, start, null, null, opensAt, closesAt, false, 1);
        }
    }

    /**
     * Правило продления последней минуты — только данные: ставка, пришедшая меньше чем за {@code window} до срока
     * лота, переносит срок на {@code extension} после времени ставки.
     */
    public record ExtensionRule(Duration window, Duration extension) {
        /** Правило дома: последняя минута, продление на минуту. */
        public static ExtensionRule house() { return new ExtensionRule(Duration.ofMinutes(1), Duration.ofMinutes(1)); }
    }

    private final Map<String, TimedLot> lots = new ConcurrentHashMap<>();
    private volatile ExtensionRule rule = ExtensionRule.house();
    private final CallLog log;
    private final SaleJournal journal;

    public TimedLots(CallLog log, SaleJournal journal) { this.log = log; this.journal = journal; }

    /** Для проверки: положить лот. */
    public TimedLots put(TimedLot lot) { lots.put(key(lot.sale(), lot.number()), lot); return this; }

    /** Для проверки: своё правило продления. */
    public TimedLots rule(ExtensionRule r) { this.rule = r; return this; }

    public TimedLot lot(String sale, int number) {
        log.add("timed " + sale + " " + number);
        return find(sale, number);
    }

    /** Лоты торгов по номерам. */
    public List<TimedLot> lots(String sale) {
        log.add("timed-lots " + sale);
        return lots.values().stream().filter(l -> l.sale().equals(sale))
                .sorted(Comparator.comparingInt(TimedLot::number)).toList();
    }

    public ExtensionRule extensionRule() {
        log.add("extension-rule");
        return rule;
    }

    /**
     * Ставка. Лот закрыт — {@link LotNotOpen}; сумма не выше текущей (без ставок — ниже старта) — {@link BidTooLow}.
     * Каждый вызов — новая ставка и запись {@code BID}.
     */
    public synchronized TimedLot bid(String sale, int number, int paddle, Money amount) {
        log.add("timed-bid " + sale + " " + number + " " + paddle + " " + amount);
        TimedLot l = find(sale, number);
        if (l.closed()) throw new LotNotOpen(sale, number);
        if (l.current() != null ? !l.current().isLessThan(amount) : amount.isLessThan(l.start())) {
            throw new BidTooLow(l.current() != null ? l.current() : l.start());
        }
        TimedLot next = new TimedLot(sale, number, l.title(), l.start(), amount, paddle, l.opensAt(), l.closesAt(),
                false, l.version() + 1);
        lots.put(key(sale, number), next);
        journal.write(sale, number, SaleJournal.Kind.BID, paddle, amount, null);
        return next;
    }

    /** Новый срок лота и запись {@code EXTENDED}. Закрытый лот — {@link LotNotOpen}. */
    public synchronized TimedLot extend(String sale, int number, Instant closesAt) {
        log.add("timed-extend " + sale + " " + number + " " + closesAt);
        TimedLot l = find(sale, number);
        if (l.closed()) throw new LotNotOpen(sale, number);
        TimedLot next = new TimedLot(sale, number, l.title(), l.start(), l.current(), l.leader(), l.opensAt(), closesAt,
                false, l.version() + 1);
        lots.put(key(sale, number), next);
        journal.write(sale, number, SaleJournal.Kind.EXTENDED, null, null, closesAt);
        return next;
    }

    /**
     * Закрыть лот: есть лидер — запись {@code HAMMER} с его паддлом и ценой, нет — {@code PASSED}. Уже закрытый —
     * {@link LotNotOpen}.
     */
    public synchronized TimedLot close(String sale, int number) {
        log.add("timed-close " + sale + " " + number);
        TimedLot l = find(sale, number);
        if (l.closed()) throw new LotNotOpen(sale, number);
        TimedLot next = new TimedLot(sale, number, l.title(), l.start(), l.current(), l.leader(), l.opensAt(),
                l.closesAt(), true, l.version() + 1);
        lots.put(key(sale, number), next);
        if (l.leader() != null) journal.write(sale, number, SaleJournal.Kind.HAMMER, l.leader(), l.current(), null);
        else journal.write(sale, number, SaleJournal.Kind.PASSED, null, null, null);
        return next;
    }

    private TimedLot find(String sale, int number) {
        TimedLot l = lots.get(key(sale, number));
        if (l == null) throw new LotNotFound(number);
        return l;
    }

    private static String key(String sale, int number) { return sale + "/" + number; }
}
