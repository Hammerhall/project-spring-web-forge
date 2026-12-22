package io.hammerhall.springweb.core.sto;

/**
 * Прилавок флеш-распродажи: распродажи и склад — те же, что у {@link FlashSales}, но каждое обращение идёт до склада и
 * обратно и занимает время, а просят у прилавка многие сразу. Сколько ответ склада идёт обратно, решает проверка —
 * воротами {@link Gate}.
 */
public final class FlashCounter {

    /** Обращение к складу: узнать о распродаже, отложить штуку. */
    public enum Call { SALE, RESERVE }

    /** Для проверки: склад уже исполнил обращение, а ответ ещё в пути. */
    public interface Gate { void pass(Call call, long sale); }

    private final FlashSales sales;
    private final Gate gate;

    public FlashCounter(FlashSales sales, Gate gate) { this.sales = sales; this.gate = gate; }

    /** Распродажа сейчас; нет — {@link NotFound} {@code FLASH_SALE}. Журнал: {@code flash 12}. */
    public FlashSales.FlashSale sale(long id) {
        FlashSales.FlashSale sale = sales.sale(id);
        gate.pass(Call.SALE, id);
        return sale;
    }

    /**
     * Отложить штуку покупателю — склад резервирует её по-настоящему. По порядку: нет распродажи — {@link NotFound}; не
     * началась — {@link FlashSaleNotStarted}; закончилась — {@link FlashSaleOver}; ничего не осталось — {@link SoldOut};
     * у покупателя уже есть штука — {@link AlreadyReserved}. Журнал: {@code flash-reserve 12 7}.
     */
    public FlashSales.Reservation reserve(long id, long customer) {
        FlashSales.Reservation reservation = sales.reserve(id, customer);
        gate.pass(Call.RESERVE, id);
        return reservation;
    }
}
