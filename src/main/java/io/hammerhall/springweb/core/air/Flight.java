package io.hammerhall.springweb.core.air;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Рейс на дату.
 *
 * <ul>
 *   <li>{@code id} — номер рейса в ядре; {@code carrier} и {@code number} — код перевозчика и номер рейса
 *       ({@code "SU"}, {@code 1402}); {@code date} — дата вылета по расписанию, местная для аэропорта вылета.</li>
 *   <li>{@code origin}, {@code destination} — коды аэропортов.</li>
 *   <li>{@code departure}, {@code arrival} — моменты вылета и прилёта по расписанию; {@code expectedDeparture},
 *       {@code expectedArrival} — ожидаемые сейчас (без задержки — те же). Это моменты, а не местное время:
 *       местное — по поясу аэропорта ({@link Airport#zone()}).</li>
 *   <li>{@code terminal}, {@code gate} — терминал и выход; {@code stand} — стоянка самолёта на перроне.</li>
 *   <li>{@code aircraft}, {@code model} — борт (регистрационный номер) и модель; {@code crew} — экипаж;
 *       {@code delayReasons} — коды причин задержки.</li>
 *   <li>{@code version} — номер состояния рейса: ставит ядро, каждая перемена — +1.</li>
 * </ul>
 */
public record Flight(long id, String carrier, int number, LocalDate date,
                     String origin, String destination,
                     Instant departure, Instant arrival,
                     Instant expectedDeparture, Instant expectedArrival,
                     FlightStatus status,
                     String terminal, String gate, String stand,
                     String aircraft, String model,
                     List<String> crew, List<String> delayReasons,
                     long version) {

    /** Рейс по расписанию: ожидаемое время — как в расписании, статус {@code SCHEDULED}, остальное пусто. */
    public static Flight scheduled(long id, String carrier, int number, LocalDate date, String origin,
                                   String destination, Instant departure, Instant arrival) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, departure, arrival,
                FlightStatus.SCHEDULED, null, null, null, null, null, List.of(), List.of(), 0);
    }

    /** Тот же рейс с другим статусом. */
    public Flight withStatus(FlightStatus value) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, value, terminal, gate, stand, aircraft, model, crew, delayReasons, version);
    }

    /** Тот же рейс с другим ожидаемым временем вылета и прилёта. */
    public Flight withExpected(Instant newDeparture, Instant newArrival) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, newDeparture,
                newArrival, status, terminal, gate, stand, aircraft, model, crew, delayReasons, version);
    }

    /** Тот же рейс с другими терминалом и выходом. */
    public Flight withGate(String newTerminal, String newGate) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, newTerminal, newGate, stand, aircraft, model, crew, delayReasons, version);
    }

    /** Тот же рейс на другой стоянке. */
    public Flight withStand(String newStand) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, terminal, gate, newStand, aircraft, model, crew, delayReasons, version);
    }

    /** Тот же рейс на другом борту. */
    public Flight withAircraft(String registration, String newModel) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, terminal, gate, stand, registration, newModel, crew, delayReasons, version);
    }

    /** Тот же рейс с другим экипажем. */
    public Flight withCrew(List<String> newCrew) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, terminal, gate, stand, aircraft, model, newCrew, delayReasons, version);
    }

    /** Тот же рейс с другими причинами задержки. */
    public Flight withDelayReasons(List<String> reasons) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, terminal, gate, stand, aircraft, model, crew, reasons, version);
    }

    Flight withVersion(long value) {
        return new Flight(id, carrier, number, date, origin, destination, departure, arrival, expectedDeparture,
                expectedArrival, status, terminal, gate, stand, aircraft, model, crew, delayReasons, value);
    }
}
