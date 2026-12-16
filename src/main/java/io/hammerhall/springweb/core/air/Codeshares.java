package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Рейсы партнёров под нашим кодом (код-шеринг): наш код рейса, дата, перевозчик-партнёр и код рейса у партнёра.
 * Статус такого рейса знает только партнёр.
 */
public final class Codeshares {

    /** Рейс под нашим кодом: наш код ({@code "SU6789"}), дата, партнёр ({@code "AF"}), код у партнёра ({@code "AF1845"}). */
    public record Codeshare(String flight, LocalDate date, String partner, String partnerFlight) {}

    private final List<Codeshare> flights = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public Codeshares(CallLog log) { this.log = log; }

    /** Для проверки: рейс партнёра под нашим кодом. */
    public Codeshares put(Codeshare codeshare) { flights.add(codeshare); return this; }

    /** Все рейсы партнёров под нашим кодом, как положены. Журнал: {@code codeshares}. */
    public List<Codeshare> flights() {
        log.add("codeshares");
        return List.copyOf(flights);
    }
}
