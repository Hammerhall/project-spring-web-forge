package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Объявления на посадку: у каждого аэропорта — свои языки объявлений в своём порядке; текст объявления рейса — на
 * каждом языке аэропорта вылета. Языки — теги ({@code ru}, {@code en}, {@code tt}); ядро сравнивает их как есть.
 */
public final class Announcements {

    private final Map<String, List<String>> languages = new ConcurrentHashMap<>();
    private final Map<String, String> airportOfFlight = new ConcurrentHashMap<>();
    private final Map<String, Map<String, String>> texts = new ConcurrentHashMap<>();
    private final CallLog log;

    public Announcements(CallLog log) { this.log = log; }

    /** Для проверки: языки объявлений аэропорта, в его порядке. */
    public Announcements airport(String airport, String... tags) { languages.put(airport, List.of(tags)); return this; }

    /** Для проверки: рейс ({@code "SU1402"}) вылетает из аэропорта. */
    public Announcements flight(String flight, String airport) { airportOfFlight.put(flight, airport); return this; }

    /** Для проверки: текст объявления рейса на языке. */
    public Announcements put(String flight, String language, String text) {
        texts.computeIfAbsent(flight, f -> new ConcurrentHashMap<>()).put(language, text);
        return this;
    }

    /** Языки объявлений рейса — языки аэропорта вылета в его порядке; рейса нет — {@link FlightNotFound}. Журнал: {@code languages <рейс>}. */
    public List<String> languages(String flight) {
        log.add("languages " + flight);
        return languages0(flight);
    }

    /**
     * Текст объявления рейса на языке {@code language} — тег ровно как у аэропорта; рейса нет —
     * {@link FlightNotFound}, языка нет среди языков аэропорта или текста нет — {@link NoAnnouncement}.
     * Журнал: {@code announcement <рейс> <язык>}.
     */
    public String text(String flight, String language) {
        log.add("announcement " + flight + " " + language);
        List<String> known = languages0(flight);
        String text = language != null && known.contains(language)
                ? Tables.find(texts.getOrDefault(flight, Map.of()), language) : null;
        if (text == null) throw new NoAnnouncement(flight, language);
        return text;
    }

    private List<String> languages0(String flight) {
        String airport = Tables.find(airportOfFlight, flight);
        if (airport == null) throw new FlightNotFound(flight);
        return languages.getOrDefault(airport, List.of());
    }
}
