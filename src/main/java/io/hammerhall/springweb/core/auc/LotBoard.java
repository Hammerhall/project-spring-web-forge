package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;

/**
 * Табло торгов: лот таким, каким его видят покупатели в зале и онлайн, — состояние и текущая цена. Своих данных у
 * табло нет: оно читает учёт лотов ({@link Lots}) по линии связи. Ответ табло идёт не сразу ({@link Gate}), и лот в
 * нём — таким, каким он был в учёте, когда табло его прочло.
 */
public final class LotBoard {

    private final CallLog log;
    private final Lots lots;
    private final Gate gate;

    public LotBoard(CallLog log, Lots lots, Gate gate) {
        this.log = log;
        this.lots = lots;
        this.gate = gate;
    }

    /** Лот на табло. Нет лота — {@link LotNotFound} сразу, без задержки. */
    public Lot read(int number) {
        log.add("board " + number);
        Lot lot = lots.find(number);
        gate.pass();
        return lot;
    }
}
