package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Табло вылетов аэропортов: строки табло на сегодня, по местному времени вылета. Каждая перемена табло аэропорта
 * двигает его ревизию.
 */
public final class DepartureBoard {

    /** Строка табло: рейс, куда (город), местное время вылета, выход, статус строкой («Посадка», «Задержан»). */
    public record Row(String flight, String destination, LocalTime time, String gate, String status) {}

    private static final Comparator<Row> BY_TIME = Comparator
            .comparing(Row::time, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Row::flight, Comparator.nullsLast(Comparator.naturalOrder()));

    private final Map<String, Map<String, Row>> boards = new HashMap<>();
    private final Map<String, Long> revisions = new HashMap<>();
    private final CallLog log;

    public DepartureBoard(CallLog log) { this.log = log; }

    /** Для проверки: строка табло аэропорта (тот же рейс — замена); ревизия +1. */
    public synchronized DepartureBoard put(String airport, Row row) {
        boards.computeIfAbsent(airport, a -> new LinkedHashMap<>()).put(row.flight(), row);
        revisions.merge(airport, 1L, Long::sum);
        return this;
    }

    /** Для проверки: убрать рейс с табло; ревизия +1. */
    public synchronized DepartureBoard remove(String airport, String flight) {
        boards.getOrDefault(airport, Collections.emptyMap()).remove(flight);
        revisions.merge(airport, 1L, Long::sum);
        return this;
    }

    /**
     * До {@code limit} строк табло аэропорта с вылетом не раньше {@code fromHour}:00, по времени. Аэропорта нет на
     * табло — пусто. Журнал: {@code departures <аэропорт> <час> <строк>}.
     */
    public synchronized List<Row> departures(String airport, int fromHour, int limit) {
        log.add("departures " + airport + " " + fromHour + " " + limit);
        return rows(airport).stream()
                .filter(r -> r.time() != null && r.time().getHour() >= fromHour)
                .limit(Math.max(0, limit))
                .toList();
    }

    /** Табло аэропорта целиком, по времени. Журнал: {@code board <аэропорт>}. */
    public synchronized List<Row> board(String airport) {
        log.add("board " + airport);
        return rows(airport);
    }

    /** Номер последней перемены табло аэропорта; перемен не было — 0. Журнал: {@code revision board <аэропорт>}. */
    public synchronized long revision(String airport) {
        log.add("revision board " + airport);
        return revisions.getOrDefault(airport, 0L);
    }

    private List<Row> rows(String airport) {
        return boards.getOrDefault(airport, Collections.emptyMap()).values().stream().sorted(BY_TIME).toList();
    }
}
