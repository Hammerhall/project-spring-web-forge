package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Оценки CSAT — «как вас обслужили», звёзды после решения заявки. Каждый вызов {@link #rate} — ещё одна оценка;
 * звёзды и комментарий ядро не проверяет.
 */
public final class Csat {

    /** Оценка: номер, заявка, бренд, оператор-исполнитель (или {@code null}), канал, звёзды, комментарий, когда. */
    public record CsatRating(long id, long ticket, String brand, Long operator, Channel channel, int stars, String comment,
                             Instant at) {}

    /**
     * Отчёт по оценкам бренда за период: сколько оценок, средняя (0, если оценок нет), сколько каких звёзд,
     * когда отчёт собран (по часам ядра).
     */
    public record CsatReport(String brand, Instant from, Instant to, int count, double average, Map<Integer, Integer> byStars,
                             Instant builtAt) {}

    private final List<CsatRating> ratings = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final SupportClock clock;
    private final Tickets tickets;
    private volatile Gate gate = Gate.open();

    /** Заявки — чтобы знать бренд и исполнителя оцениваемой заявки. */
    public Csat(CallLog log, SupportClock clock, Tickets tickets) { this.log = log; this.clock = clock; this.tickets = tickets; }

    /** Для проверки: положить оценку. */
    public Csat put(CsatRating rating) {
        ratings.add(rating);
        ids.accumulateAndGet(rating.id() + 1, Math::max);
        return this;
    }

    /** Для проверки: задержка сборки отчёта ({@link #report}). */
    public Csat gate(Gate gate) { this.gate = gate; return this; }

    /** Для проверки: сколько оценок записано всего. */
    public int count() { return ratings.size(); }

    /** Записать оценку заявки. Нет заявки — {@link TicketNotFound}, стёрта — {@link TicketErased}; статус не проверяется. */
    public CsatRating rate(long ticket, Channel channel, int stars, String comment) {
        log.add("rate " + ticket + " " + stars);
        Ticket t = tickets.store().ticket(ticket);
        CsatRating rating = new CsatRating(ids.getAndIncrement(), ticket, t.brand(), t.assignee(), channel, stars, comment,
                clock.now());
        ratings.add(rating);
        return rating;
    }

    /** Оценки бренда с {@code from} включительно до {@code to} не включительно, по времени. */
    public List<CsatRating> ratings(String brand, Instant from, Instant to) {
        log.add("ratings " + brand + " " + from + " " + to);
        return select(brand, from, to);
    }

    /** Оценки одной заявки по времени. */
    public List<CsatRating> ofTicket(long ticket) {
        log.add("ticket-ratings " + ticket);
        return ratings.stream().filter(r -> r.ticket() == ticket).sorted(BY_TIME).toList();
    }

    /** Отчёт по оценкам бренда за период — долгий вызов: проходит через {@link #gate}. */
    public CsatReport report(String brand, Instant from, Instant to) {
        log.add("report " + brand + " " + from + " " + to);
        gate.pass();
        List<CsatRating> chosen = select(brand, from, to);
        Map<Integer, Integer> byStars = new TreeMap<>();
        chosen.forEach(r -> byStars.merge(r.stars(), 1, Integer::sum));
        double average = chosen.stream().mapToInt(CsatRating::stars).average().orElse(0);
        return new CsatReport(brand, from, to, chosen.size(), average, Collections.unmodifiableMap(byStars), clock.now());
    }

    private List<CsatRating> select(String brand, Instant from, Instant to) {
        return ratings.stream().filter(r -> r.brand().equals(brand) && !r.at().isBefore(from) && r.at().isBefore(to))
                .sorted(BY_TIME).toList();
    }

    private static final Comparator<CsatRating> BY_TIME = Comparator.comparing(CsatRating::at).thenComparingLong(CsatRating::id);
}
