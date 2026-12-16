package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Пересадка пассажиров отменённого рейса на другие рейсы: план пересадки, перенос пассажира (место на новом рейсе
 * держится за ним) и освобождение места. Перенос долгий: перед каждым ядро проходит {@link Gate}.
 *
 * <p>Ядро не помнит, освобождено ли место: каждый вызов {@link #release} — настоящее освобождение места на рейсе,
 * в том числе повторное.
 */
public final class Reaccommodation {

    /** Шаг плана: пассажира билета — на рейс {@code toFlight}. */
    public record Move(String ticket, long toFlight) {}

    /** Место, занятое переносом: номер, билет, рейс, кресло. */
    public record Hold(long id, String ticket, long flight, String seat) {}

    private final Map<Long, List<Move>> plans = new HashMap<>();
    private final Map<Long, Hold> held = new LinkedHashMap<>();
    private final Map<Long, Integer> seatsTaken = new HashMap<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final Gate gate;

    public Reaccommodation(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: план пересадки пассажиров отменённого рейса. */
    public synchronized Reaccommodation plan(long flight, Move... moves) {
        plans.put(flight, List.of(moves));
        return this;
    }

    /** План пересадки пассажиров рейса, по порядку; плана нет — {@link FlightNotFound}. Журнал: {@code plan <рейс>}. */
    public synchronized List<Move> plan(long flight) {
        log.add("plan " + flight);
        List<Move> plan = plans.get(flight);
        if (plan == null) throw new FlightNotFound(flight);
        return plan;
    }

    /**
     * Перенести пассажира билета на рейс: место на рейсе занимается за ним. Каждый вызов — новое занятое место.
     * Журнал: {@code move <билет> <рейс>}.
     */
    public Hold move(String ticket, long toFlight) {
        log.add("move " + ticket + " " + toFlight);
        gate.pass();
        synchronized (this) {
            int n = seatsTaken.merge(toFlight, 1, Integer::sum) - 1;
            Hold hold = new Hold(ids.getAndIncrement(), ticket, toFlight, (30 + n / 6) + String.valueOf("ABCDEF".charAt(n % 6)));
            held.put(hold.id(), hold);
            return hold;
        }
    }

    /** Освободить место переноса. Без проверок: каждый вызов освобождает. Журнал: {@code release <номер места>}. */
    public synchronized void release(long hold) {
        log.add("release " + hold);
        held.remove(hold);
    }

    /** Для проверки: места, которые сейчас заняты переносом, по порядку. */
    public synchronized List<Hold> held() { return List.copyOf(new ArrayList<>(held.values())); }
}
