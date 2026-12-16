package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Зал торгов: какой лот на кафедре, текущая цена, ставки зала и онлайн, удар молотка. Каждое действие меняет лот в
 * {@link Lots} (состояние, текущая цена, версия) и дописывает запись в {@link SaleJournal}.
 *
 * <p>Ядро проверяет только то, без чего ставки нет: лот открыт в зале и ставка выше текущей цены (без ставок — не
 * ниже старта). Шаг, лимит участника, часы и раунды — не его забота. Удар молотка ядро записывает как сказано:
 * второй удар по тому же лоту — ещё одна запись.
 */
public final class SaleRoom {

    /**
     * Что сейчас в зале: открытый лот ({@code null} — кафедра пуста), текущая цена (ставок не было — старт),
     * лидер (номер паддла; ставок не было — {@code null}), раунд лота и версия лота.
     */
    public record RoomState(String sale, Integer lot, Money price, Integer leader, int round, long version) {}

    private final Map<String, Integer> openLots = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> leaders = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> rounds = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Lots lots;
    private final SaleJournal journal;

    public SaleRoom(CallLog log, Lots lots, SaleJournal journal) {
        this.log = log; this.lots = lots; this.journal = journal;
    }

    /** Открыть лот на кафедре: лот — «идут торги», запись {@code OPENED} со стартовой ценой. */
    public synchronized SaleJournal.Entry open(String sale, int lot) {
        log.add("room-open " + sale + " " + lot);
        Lot opened = lots.change(lot, l -> l.withState(LotState.ON_SALE));
        openLots.put(sale, lot);
        rounds.putIfAbsent(lot, 1);
        return journal.write(sale, lot, SaleJournal.Kind.OPENED, null, opened.start(), null);
    }

    /** Что сейчас в зале. */
    public RoomState state(String sale) {
        log.add("room " + sale);
        Integer lot = openLots.get(sale);
        if (lot == null) return new RoomState(sale, null, null, null, 0, 0);
        Lot l = lots.find(lot);
        return new RoomState(sale, lot, l.current() != null ? l.current() : l.start(), leaders.get(lot),
                rounds.getOrDefault(lot, 1), l.version());
    }

    /**
     * Ставка в зале или онлайн. Лот не открыт на этих торгах — {@link LotNotOpen}; сумма не выше текущей цены (без
     * ставок — ниже старта) — {@link BidTooLow}. Принятая ставка — новая текущая цена лота и запись {@code BID}.
     */
    public synchronized SaleJournal.Entry bid(String sale, int lot, int paddle, Money amount) {
        log.add("room-bid " + sale + " " + lot + " " + paddle + " " + amount);
        if (!Objects.equals(openLots.get(sale), lot)) throw new LotNotOpen(sale, lot);
        Lot l = lots.find(lot);
        if (l.current() != null ? !l.current().isLessThan(amount) : amount.isLessThan(l.start())) {
            throw new BidTooLow(l.current() != null ? l.current() : l.start());
        }
        lots.change(lot, x -> x.withCurrent(amount));
        leaders.put(lot, paddle);
        return journal.write(sale, lot, SaleJournal.Kind.BID, paddle, amount, null);
    }

    /** Удар молотка: лот продан паддлу за цену. Ядро записывает удар как сказано, без проверок раунда и цены. */
    public synchronized SaleJournal.Entry hammer(String sale, int lot, int paddle, Money price) {
        log.add("hammer " + sale + " " + lot + " " + paddle + " " + price);
        lots.change(lot, x -> x.withState(LotState.SOLD).withCurrent(price));
        leaders.put(lot, paddle);
        openLots.remove(sale, lot);
        return journal.write(sale, lot, SaleJournal.Kind.HAMMER, paddle, price, null);
    }

    /** Лот не продан. */
    public synchronized SaleJournal.Entry pass(String sale, int lot) {
        log.add("pass " + sale + " " + lot);
        lots.change(lot, x -> x.withState(LotState.UNSOLD));
        openLots.remove(sale, lot);
        return journal.write(sale, lot, SaleJournal.Kind.PASSED, null, null, null);
    }

    /** Переоткрыть спорный лот: новый раунд, лот снова на кафедре с прежней ценой. */
    public synchronized SaleJournal.Entry reopen(String sale, int lot) {
        log.add("reopen " + sale + " " + lot);
        Lot l = lots.change(lot, x -> x.withState(LotState.ON_SALE));
        rounds.merge(lot, 1, Integer::sum);
        openLots.put(sale, lot);
        return journal.write(sale, lot, SaleJournal.Kind.REOPENED, null, l.current(), null);
    }

    /** Раунд лота: 1 — с первого открытия, каждое переоткрытие — следующий. */
    public int round(String sale, int lot) {
        log.add("round " + sale + " " + lot);
        lots.find(lot);
        return rounds.getOrDefault(lot, 1);
    }
}
