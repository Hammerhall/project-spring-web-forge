package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Посадка в самолёт у выхода: сканер отмечает пассажира кресла. Ядро помнит, кто, где и когда сел; время посадки и
 * выход ядро не проверяет — отмечает в любой момент и с любого выхода.
 */
public final class Boarding {

    /** Пассажир на борту: рейс, кресло, билет, имя, выход, время по часам ядра, порядковый номер посадки на рейс. */
    public record Boarded(long flight, String seat, String ticket, String passenger, String gate, Instant at,
                          int order) {}

    private record Holder(String ticket, String name) {}

    private final Map<Long, Map<String, Holder>> seats = new HashMap<>();
    private final Map<Long, Map<String, Boarded>> boarded = new HashMap<>();
    private final CallLog log;
    private final Clock clock;

    public Boarding(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: на рейсе в кресле {@code seat} летит пассажир с билетом {@code ticket}. */
    public synchronized Boarding passenger(long flight, String seat, String ticket, String name) {
        seats.computeIfAbsent(flight, f -> new HashMap<>()).put(seat, new Holder(ticket, name));
        return this;
    }

    /**
     * Отметить посадку пассажира кресла. В кресле никто не числится — {@link NoPassengerInSeat}; пассажир уже на
     * борту — {@link AlreadyBoarded} с той, первой посадкой. Журнал: {@code boarding <рейс> <кресло> <выход>}.
     */
    public synchronized Boarded board(long flight, String seat, String gate) {
        log.add("boarding " + flight + " " + seat + " " + gate);
        Map<String, Holder> onFlight = seats.get(flight);
        Holder holder = onFlight == null ? null : onFlight.get(seat);
        if (holder == null) throw new NoPassengerInSeat(flight, seat);
        Map<String, Boarded> onBoard = boarded.computeIfAbsent(flight, f -> new HashMap<>());
        Boarded first = onBoard.get(seat);
        if (first != null) throw new AlreadyBoarded(first);
        Boarded now = new Boarded(flight, seat, holder.ticket(), holder.name(), gate, clock.instant(), onBoard.size() + 1);
        onBoard.put(seat, now);
        return now;
    }

    /** Кто на борту, по порядку посадки. Журнал: {@code boarded <рейс>}. */
    public synchronized List<Boarded> boarded(long flight) {
        log.add("boarded " + flight);
        List<Boarded> all = new ArrayList<>(boarded.getOrDefault(flight, Map.of()).values());
        all.sort(Comparator.comparingInt(Boarded::order));
        return List.copyOf(all);
    }
}
