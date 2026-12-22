package io.hammerhall.springweb.core.auc;

import java.util.List;
import java.util.function.Consumer;

/**
 * Протокол торгов: журнал {@link SaleJournal} для тех, кто его читает, — сайт, онлайн-зал, ревизор. Своих записей у
 * протокола нет, писать в него нельзя: он читает журнал по линии связи. Ответ идёт не сразу ({@link Gate}), а торги
 * его не ждут: в ответе — записи, которые были в журнале, когда протокол его прочёл; что записали, пока ответ шёл,
 * в него не попало.
 *
 * <p>Обращения пишет в журнал обращений сам {@link SaleJournal}: «journal-after …», «journal-last …»,
 * «journal-subscribe …».
 */
public final class SaleProtocol {

    /** Больше записей за раз журнал не спрашивают: «все, сколько есть» ({@code Integer.MAX_VALUE}) — тоже просьба. */
    private static final int MOST = Integer.MAX_VALUE / 2;

    private final SaleJournal journal;
    private final Gate gate;

    public SaleProtocol(SaleJournal journal, Gate gate) {
        this.journal = journal;
        this.gate = gate;
    }

    /**
     * До {@code limit} записей торгов с номером больше {@code seq}, по порядку; {@code seq = 0} — с начала. Нет
     * торгов — {@link SaleNotFound} сразу, без задержки.
     */
    public List<SaleJournal.Entry> after(String sale, long seq, int limit) {
        List<SaleJournal.Entry> read = journal.after(sale, seq, Math.min(limit, MOST));
        gate.pass();
        return read;
    }

    /** Номер последней записи торгов; записей нет — 0. Нет торгов — {@link SaleNotFound} сразу, без задержки. */
    public long last(String sale) {
        long read = journal.last(sale);
        gate.pass();
        return read;
    }

    /**
     * Подписка на новые записи торгов: слушатель зовётся в потоке того, кто записал, и пока он не вернулся, журнал
     * занят — и запись, и чтение ждут. Прошлых записей подписка не присылает. Нет торгов — {@link SaleNotFound}.
     */
    public Subscription subscribe(String sale, Consumer<SaleJournal.Entry> listener) {
        return journal.subscribe(sale, listener);
    }
}
