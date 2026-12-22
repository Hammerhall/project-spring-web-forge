package io.hammerhall.springweb.core.sto;

import java.util.List;

/**
 * Связь с перевозчиком: журнал статусов доставки и подписка на новые — те же, что у {@link Tracking}, но каждое
 * обращение идёт по сети и занимает время. Перевозчик присылает статусы из своего потока когда угодно: между двумя
 * обращениями и посреди любого из них. Что случится посреди обращения, решает проверка — воротами {@link Gate}.
 */
public final class CarrierLine {

    /** Обращение к перевозчику: чтение журнала, подписка. */
    public enum Call { JOURNAL, SUBSCRIBE }

    /** Для проверки: перевозчик уже исполнил обращение, а ответ ещё в пути. */
    public interface Gate { void pass(Call call, long order); }

    private final Tracking tracking;
    private final Gate gate;

    public CarrierLine(Tracking tracking, Gate gate) { this.tracking = tracking; this.gate = gate; }

    /**
     * Статусы заказа с номером больше {@code afterSeq} ({@code 0} — все), по порядку; статусов нет — пустой список.
     * Журнал: {@code tracking 100001 3}.
     */
    public List<Tracking.TrackingEvent> since(long order, long afterSeq) {
        List<Tracking.TrackingEvent> found = tracking.since(order, afterSeq);
        gate.pass(Call.JOURNAL, order);
        return found;
    }

    /**
     * Подписаться на новые статусы заказа (прошлых подписка не присылает). Журнал: {@code tracking-subscribe 100001},
     * снятие — {@code tracking-cancel 100001}.
     */
    public Subscription subscribe(long order, Tracking.Listener listener) {
        Subscription subscription = tracking.subscribe(order, listener);
        gate.pass(Call.SUBSCRIBE, order);
        return subscription;
    }
}
