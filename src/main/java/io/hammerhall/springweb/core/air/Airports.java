package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Справочник аэропортов: по коду ИАТА — аэропорт с городом, страной и часовым поясом.
 *
 * <p>Отказы: кода нет — {@link AirportNotFound}; аэропорт закрыт навсегда — {@link AirportRetired} (с кодом
 * аэропорта, куда ушли рейсы). Справочник по коду может быть сломан — тогда сбой {@link IllegalStateException}.
 * Код ядро не разбирает и не исправляет: {@code "svo"} и {@code " SVO"} — не {@code SVO}.
 */
public final class Airports {

    private final Map<String, Airport> airports = new ConcurrentHashMap<>();
    private final Map<String, String> retired = new ConcurrentHashMap<>();
    private final Set<String> failing = ConcurrentHashMap.newKeySet();
    private final CallLog log;

    public Airports(CallLog log) { this.log = log; }

    /** Для проверки: положить аэропорт (тот же код — замена). */
    public Airports put(Airport airport) { airports.put(airport.code(), airport); return this; }

    /** Для проверки: аэропорт {@code code} закрыт навсегда, его рейсы ушли в {@code successor}. */
    public Airports retire(String code, String successor) { retired.put(code, successor); return this; }

    /** Для проверки: справочник по этому коду отвечает сбоем. */
    public Airports fail(String code) { failing.add(code); return this; }

    /** Аэропорт по коду ИАТА. Журнал: {@code airport <код>}. */
    public Airport airport(String code) {
        log.add("airport " + code);
        if (code != null && failing.contains(code)) {
            throw new IllegalStateException("справочник аэропортов не отвечает: " + code);
        }
        String successor = Tables.find(retired, code);
        if (successor != null) throw new AirportRetired(code, successor);
        Airport airport = Tables.find(airports, code);
        if (airport == null) throw new AirportNotFound(code);
        return airport;
    }

    /** Все аэропорты по порядку кодов. Журнал: {@code airports}. */
    public List<Airport> all() {
        log.add("airports");
        return airports.values().stream().sorted(Comparator.comparing(Airport::code)).toList();
    }

    /** Аэропорты города по коду города ({@code MOW}); такого кода нет — пусто. Журнал: {@code city <код>}. */
    public List<Airport> inCity(String cityCode) {
        log.add("city " + cityCode);
        return airports.values().stream()
                .filter(a -> cityCode != null && cityCode.equals(a.cityCode()))
                .sorted(Comparator.comparing(Airport::code))
                .toList();
    }
}
