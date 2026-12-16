package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Занятость кресел на рейсах: какие кресла заняты и кто где сидит. Ядро отвечает и по одному рейсу, и пачкой;
 * каждое обращение — дорогое. Пересадку на кресло ядро не проверяет: есть ли такое кресло, свободно ли оно, подходит
 * ли по классу — не его забота; какое кресло передали, такое и записано.
 */
public final class Seating {

    private static final Comparator<String> SEATS = Comparator.nullsFirst(Comparator.naturalOrder());

    /** Рейс → кресло → билет; {@code ""} — кресло занято пассажиром, которого проверка не назвала. */
    private final Map<Long, Map<String, String>> seats = new HashMap<>();
    private final CallLog log;

    public Seating(CallLog log) { this.log = log; }

    /** Для проверки: кресла рейса заняты. */
    public synchronized Seating occupy(long flight, String... codes) {
        Map<String, String> onFlight = seats.computeIfAbsent(flight, f -> new HashMap<>());
        for (String code : codes) onFlight.put(code, "");
        return this;
    }

    /** Занятые кресла рейса по порядку кодов. Журнал: {@code occupied <рейс>}. */
    public synchronized Set<String> occupied(long flight) {
        log.add("occupied " + flight);
        return taken(flight);
    }

    /**
     * Занятые кресла нескольких рейсов одним обращением: рейс — его занятые кресла, в порядке запроса.
     * Журнал: {@code occupied-batch <рейс>,<рейс>} — рейсы как их передали.
     */
    public synchronized Map<Long, Set<String>> occupied(Collection<Long> flights) {
        log.add("occupied-batch " + Tables.joined(flights));
        Map<Long, Set<String>> found = new LinkedHashMap<>();
        for (Long flight : Tables.copy(flights)) if (flight != null) found.computeIfAbsent(flight, this::taken);
        return Collections.unmodifiableMap(found);
    }

    /**
     * Посадить пассажира билета в кресло рейса; прежнее кресло этого билета на рейсе освобождается. Без проверок.
     * Журнал: {@code seat <рейс> <билет> <кресло>}.
     */
    public synchronized void assign(long flight, String ticket, String seat) {
        log.add("seat " + flight + " " + ticket + " " + seat);
        Map<String, String> onFlight = seats.computeIfAbsent(flight, f -> new HashMap<>());
        onFlight.values().removeIf(t -> Objects.equals(t, ticket));
        onFlight.put(seat, ticket);
    }

    /** Кресло пассажира билета на рейсе; не посажен — пусто. Журнал: {@code seat-of <рейс> <билет>}. */
    public synchronized Optional<String> seatOf(long flight, String ticket) {
        log.add("seat-of " + flight + " " + ticket);
        return seats.getOrDefault(flight, Map.of()).entrySet().stream()
                .filter(e -> Objects.equals(e.getValue(), ticket) && !"".equals(e.getValue()))
                .map(Map.Entry::getKey).findFirst();
    }

    private Set<String> taken(long flight) {
        Set<String> found = new TreeSet<>(SEATS);
        found.addAll(seats.getOrDefault(flight, Map.of()).keySet());
        return Collections.unmodifiableSet(found);
    }
}
