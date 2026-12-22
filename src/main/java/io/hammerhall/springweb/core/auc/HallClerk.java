package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;

/**
 * Сотрудник онлайн-стола: объявляет в зале ставки тех, кто торгуется с сайта и из приложения. Правила — как у зала
 * ({@link SaleRoom#bid}): лот на кафедре и сумма выше текущей цены. Повторов сотрудник не узнаёт: каждый вызов —
 * новая ставка в зале.
 *
 * <p>Дорога в зал и обратно занимает время ({@link Gate}, по разу в каждую сторону), а торги его не ждут: пока он
 * идёт в зал, цена может уйти, пока возвращается — ставка уже записана в журнал. Одновременных ставок он берёт
 * сколько угодно, друг друга они не ждут.
 *
 * <p>В журнал обращений пишет «clerk-bid торги лот табличка сумма»; ставку в зале — «room-bid …» — пишет сам зал.
 */
public final class HallClerk {

    private final CallLog log;
    private final Sales sales;
    private final SaleRoom room;
    private final Gate way;

    public HallClerk(CallLog log, Sales sales, SaleRoom room, Gate way) {
        this.log = log; this.sales = sales; this.room = room; this.way = way;
    }

    /**
     * Объявить ставку в зале и вернуться с записью журнала. Лот не на кафедре — {@link LotNotOpen}; сумма не выше
     * текущей цены (без ставок — ниже старта) — {@link BidTooLow} с этой ценой; об отказе сотрудник тоже узнаёт в
     * зале. Нет торгов — {@link SaleNotFound} сразу, без дороги.
     */
    public SaleJournal.Entry bid(String sale, int lot, int paddle, Money amount) {
        log.add("clerk-bid " + sale + " " + lot + " " + paddle + " " + amount);
        sales.find(sale);
        way.pass();
        try {
            return room.bid(sale, lot, paddle, amount);
        } finally {
            way.pass();
        }
    }
}
