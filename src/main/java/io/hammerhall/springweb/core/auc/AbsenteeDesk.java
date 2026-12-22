package io.hammerhall.springweb.core.auc;

/**
 * Стол заочных поручений: записывает поручения в книгу дома ({@link AbsenteeBids}). Запись занимает время
 * ({@link Gate}): поручение в книге уже есть, а ответа ещё нет. Правил дома стол не проверяет — ни начала торгов, ни
 * состояния лота, ни повторов: каждый {@link #place} — новое поручение.
 */
public final class AbsenteeDesk {

    private final AbsenteeBids bids;
    private final Gate gate;

    public AbsenteeDesk(AbsenteeBids bids, Gate gate) {
        this.bids = bids;
        this.gate = gate;
    }

    /** Записать новое поручение клиента на лот до суммы {@code max}; {@code channel} — откуда оно пришло. */
    public AbsenteeBids.AbsenteeBid place(int lot, long client, Money max, String channel) {
        AbsenteeBids.AbsenteeBid bid = bids.place(lot, client, max, channel);
        gate.pass();
        return bid;
    }
}
