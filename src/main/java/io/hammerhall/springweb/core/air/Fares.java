package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Тарифы и предложения: тарифы направления на дату для кассы и готовые предложения перелёта для поиска. Запрос ядро
 * не проверяет: какие коды, даты и числа пассажиров передали — по таким и ищет.
 */
public final class Fares {

    /** Тариф на рейс: рейс, дата, местное время вылета, класс, тарифный код, валюта и цена — за всех взрослых запроса. */
    public record Quote(String flight, LocalDate date, LocalTime departure, Cabin cabin, String basis, String currency,
                        BigDecimal price) {}

    /** Предложение перелёта: номер, рейсы туда (и обратно), валюта и итог за всех пассажиров. */
    public record Offer(String id, List<String> flights, String currency, BigDecimal total) {}

    private record Direction(String from, String to) {}

    private final Map<Direction, List<Quote>> quotes = new ConcurrentHashMap<>();
    private final Map<Direction, List<Offer>> offers = new ConcurrentHashMap<>();
    private final CallLog log;

    public Fares(CallLog log) { this.log = log; }

    /** Для проверки: тариф направления — цена за одного взрослого. */
    public Fares quote(String from, String to, Quote quote) {
        quotes.computeIfAbsent(new Direction(from, to), d -> new CopyOnWriteArrayList<>()).add(quote);
        return this;
    }

    /** Для проверки: готовое предложение направления. */
    public Fares offer(String from, String to, Offer offer) {
        offers.computeIfAbsent(new Direction(from, to), d -> new CopyOnWriteArrayList<>()).add(offer);
        return this;
    }

    /**
     * Тарифы направления на дату, цена — за {@code adults} взрослых (цена одного × число). Ничего не нашлось —
     * пусто. Журнал: {@code fares <откуда> <куда> <дата> <взрослых>}.
     */
    public List<Quote> fares(String from, String to, LocalDate date, int adults) {
        log.add("fares " + from + " " + to + " " + date + " " + adults);
        BigDecimal times = BigDecimal.valueOf(adults);
        return quotes.getOrDefault(new Direction(from, to), List.of()).stream()
                .filter(q -> Objects.equals(q.date(), date))
                .map(q -> new Quote(q.flight(), q.date(), q.departure(), q.cabin(), q.basis(), q.currency(),
                        q.price() == null ? null : q.price().multiply(times)))
                .toList();
    }

    /**
     * Предложения направления — как положены, без отбора по датам и пассажирам. Журнал:
     * {@code offers <откуда> <куда> <туда> <обратно> <взрослых> <детей> <младенцев>}.
     */
    public List<Offer> offers(String from, String to, LocalDate out, LocalDate back, int adults, int children,
                              int infants) {
        log.add("offers " + from + " " + to + " " + out + " " + back + " " + adults + " " + children + " " + infants);
        return List.copyOf(offers.getOrDefault(new Direction(from, to), List.of()));
    }
}
