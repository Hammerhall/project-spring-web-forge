package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * Расписание авиакомпании: строки расписания по направлениям и варианты перелёта по датам — с выборкой «как в базе»:
 * фильтр, порядок, смещение и предел.
 */
public final class Schedule {

    /**
     * Строка расписания направления: рейс, откуда, куда, местное время вылета и прилёта, дни недели
     * ({@code "1234567"} — каждый день, {@code "1.3.5.."} — пн, ср, пт), модель самолёта.
     */
    public record Entry(String flight, String from, String to, LocalTime departure, LocalTime arrival, String days,
                        String model) {}

    /**
     * Вариант перелёта на дату: рейс (у пересадочного — рейсы через {@code "/"}), перевозчик, откуда, куда, дата
     * вылета, моменты вылета и прилёта, аэропорты пересадок ({@code via}; пусто — прямой).
     */
    public record Option(String flight, String carrier, String from, String to, LocalDate date, Instant departure,
                         Instant arrival, List<String> via) {

        /** В пути: от вылета до прилёта. */
        public Duration duration() { return Duration.between(departure, arrival); }
    }

    /**
     * Условия выборки; {@code null} — без условия. {@code from}, {@code to} — код аэропорта или код города (тогда
     * подходит любой аэропорт города); {@code since}, {@code until} — даты вылета включительно.
     */
    public record Query(String from, String to, LocalDate since, LocalDate until, String carrier, boolean directOnly) {}

    /** Порядок выборки: по моменту вылета или по времени в пути (при равенстве — по вылету). */
    public enum Order { DEPARTURE, DURATION }

    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private final List<Option> options = new CopyOnWriteArrayList<>();
    private final Map<String, Set<String>> cities = new ConcurrentHashMap<>();
    private final CallLog log;

    public Schedule(CallLog log) { this.log = log; }

    /** Для проверки: строка расписания. */
    public Schedule put(Entry entry) { entries.add(entry); return this; }

    /** Для проверки: вариант перелёта. */
    public Schedule put(Option option) { options.add(option); return this; }

    /** Для проверки: город {@code cityCode} и его аэропорты. */
    public Schedule city(String cityCode, String... airports) { cities.put(cityCode, Set.of(airports)); return this; }

    /** Строки расписания направления (коды аэропортов, как есть). Журнал: {@code timetable <откуда> <куда>}. */
    public List<Entry> timetable(String from, String to) {
        log.add("timetable " + from + " " + to);
        return entries.stream().filter(e -> Objects.equals(e.from(), from) && Objects.equals(e.to(), to)).toList();
    }

    /**
     * Варианты по условиям, в порядке {@code order} ({@code null} — как положены), пропустив {@code offset} первых,
     * не больше {@code limit}. Перевёрнутые даты — просто пустая выборка. Отрицательные смещение или предел —
     * {@link IllegalArgumentException}, как у базы. Журнал: {@code schedule <условия> <порядок> <смещение> <предел>}.
     */
    public List<Option> search(Query query, Order order, int offset, int limit) {
        log.add("schedule " + describe(query) + " " + order + " " + offset + " " + limit);
        if (offset < 0 || limit < 0) throw new IllegalArgumentException("смещение и предел — не меньше нуля");
        Stream<Option> found = matching(query);
        if (order == Order.DEPARTURE) found = found.sorted(Comparator.comparing(Option::departure));
        if (order == Order.DURATION) {
            found = found.sorted(Comparator.comparing(Option::duration).thenComparing(Option::departure));
        }
        return found.skip(offset).limit(limit).toList();
    }

    /** Сколько вариантов подходит под условия. Журнал: {@code schedule-count <условия>}. */
    public int count(Query query) {
        log.add("schedule-count " + describe(query));
        return (int) matching(query).count();
    }

    private Stream<Option> matching(Query q) {
        Query query = q == null ? new Query(null, null, null, null, null, false) : q;
        return options.stream()
                .filter(o -> place(o.from(), query.from()) && place(o.to(), query.to()))
                .filter(o -> query.since() == null || !o.date().isBefore(query.since()))
                .filter(o -> query.until() == null || !o.date().isAfter(query.until()))
                .filter(o -> query.carrier() == null || query.carrier().equals(o.carrier()))
                .filter(o -> !query.directOnly() || o.via() == null || o.via().isEmpty());
    }

    private boolean place(String airport, String wanted) {
        if (wanted == null || wanted.equals(airport)) return true;
        Set<String> city = Tables.find(cities, wanted);
        return city != null && city.contains(airport);
    }

    private static String describe(Query q) {
        return q == null ? "-" : q.from() + " " + q.to() + " " + q.since() + " " + q.until() + " " + q.carrier()
                + " " + (q.directOnly() ? "direct" : "any");
    }
}
