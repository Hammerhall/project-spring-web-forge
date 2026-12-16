package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Путешественники программы лояльности и их перелёты. */
public final class Travellers {

    /** Перелёт путешественника: рейс, дата, откуда, куда, класс. */
    public record Trip(String flight, LocalDate date, String from, String to, Cabin cabin) {}

    private static final Comparator<Trip> BY_DATE = Comparator
            .comparing(Trip::date, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Trip::flight, Comparator.nullsLast(Comparator.naturalOrder()));

    private final Map<Long, List<Trip>> trips = new ConcurrentHashMap<>();
    private final CallLog log;

    public Travellers(CallLog log) { this.log = log; }

    /** Для проверки: путешественник есть (пока без перелётов). */
    public Travellers traveller(long id) { trips.computeIfAbsent(id, t -> new CopyOnWriteArrayList<>()); return this; }

    /** Для проверки: перелёт путешественника. */
    public Travellers put(long id, Trip trip) {
        trips.computeIfAbsent(id, t -> new CopyOnWriteArrayList<>()).add(trip);
        return this;
    }

    /**
     * Перелёты с даты {@code since} включительно, по дате; {@code null} — все. Путешественника нет —
     * {@link TravellerNotFound}. Журнал: {@code segments <путешественник> <дата>}.
     */
    public List<Trip> segments(long id, LocalDate since) {
        log.add("segments " + id + " " + since);
        List<Trip> list = trips.get(id);
        if (list == null) throw new TravellerNotFound(id);
        return list.stream().filter(t -> since == null || (t.date() != null && !t.date().isBefore(since)))
                .sorted(BY_DATE).toList();
    }
}
