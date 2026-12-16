package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Брони: поиск по коду, создание, оплата, отмена, возврат денег, правка пассажира и перелётов. Каждая перемена брони
 * — версия +1.
 *
 * <p>Ядро бронирования ничего не проверяет за клиента: ни данных пассажиров и документов, ни стыковки перелётов, ни
 * срока брони по часам, ни того, был ли уже возврат. Каждый вызов {@link #pay} — настоящее списание, каждый
 * {@link #refund} — настоящий возврат.
 */
public final class Bookings {

    /** Платёж по брони: номер, бронь, валюта, сумма, время по часам ядра. */
    public record Payment(long id, String pnr, String currency, BigDecimal amount, Instant at) {}

    /** Возврат денег по брони: номер, бронь, валюта, сумма, время по часам ядра. */
    public record Refund(long id, String pnr, String currency, BigDecimal amount, Instant at) {}

    private record Bookable(Segment segment, Fare fare) {}

    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Map<String, Booking> bookings = new HashMap<>();
    private final Map<Long, Bookable> bookable = new HashMap<>();
    private final AtomicLong pnrs = new AtomicLong(1);
    private final AtomicLong payments = new AtomicLong(60_001);
    private final AtomicLong refunds = new AtomicLong(80_001);
    private final CallLog log;
    private final Clock clock;
    private Duration holdFor = Duration.ofMinutes(30);

    public Bookings(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить бронь как есть. */
    public synchronized Bookings put(Booking booking) { bookings.put(booking.pnr(), booking); return this; }

    /** Для проверки: на рейс {@code segment.flightId()} можно бронировать; перелёт и цена — такими лягут в бронь. */
    public synchronized Bookings bookable(Segment segment, Fare fare) {
        bookable.put(segment.flightId(), new Bookable(segment, fare));
        return this;
    }

    /** Для проверки: сколько держится новая бронь без оплаты (по умолчанию 30 минут). */
    public synchronized Bookings holdFor(Duration duration) { this.holdFor = duration; return this; }

    /** Для проверки: ядро отметило, что срок брони вышел, — {@code EXPIRED}. */
    public synchronized Bookings expire(String pnr) { change(pnr, b -> status(b, BookingStatus.EXPIRED)); return this; }

    /** Бронь по коду; нет — {@link BookingNotFound}. Журнал: {@code booking <код>}. */
    public synchronized Booking booking(String pnr) {
        log.add("booking " + pnr);
        return find(pnr);
    }

    /**
     * Новая бронь на рейс: {@code HELD}, держится {@link #holdFor} от часов ядра, перелёт и цена — заданные для рейса.
     * Пассажиров ядро не проверяет. Рейс не бронируется — {@link FlightNotFound}. Журнал: {@code book <рейс> <пассажиров>}.
     */
    public synchronized Booking create(long flightId, List<Passenger> passengers) {
        List<Passenger> list = Tables.copy(passengers);
        log.add("book " + flightId + " " + list.size());
        Bookable offer = bookable.get(flightId);
        if (offer == null) throw new FlightNotFound(flightId);
        Instant now = clock.instant();
        String pnr = nextPnr();
        Booking booking = new Booking(pnr, BookingStatus.HELD, list, List.of(offer.segment()), offer.fare(), null, null,
                now, now.plus(holdFor), 1);
        bookings.put(pnr, booking);
        return booking;
    }

    /** Бронь принята, но до регистрации нужен документ: {@code DOCUMENTS_PENDING}. Журнал: {@code documents-pending <код>}. */
    public synchronized Booking awaitDocuments(String pnr) {
        log.add("documents-pending " + pnr);
        return change(pnr, b -> status(b, BookingStatus.DOCUMENTS_PENDING));
    }

    /**
     * Оплатить бронь на её итог: списание и {@code TICKETED}. Платят брони {@code HELD} и {@code DOCUMENTS_PENDING};
     * остальные — {@link BookingNotPayable}. Срок брони ядро не сверяет с часами: пока бронь не отмечена
     * {@code EXPIRED}, она оплачивается. Журнал: {@code pay <код>}.
     */
    public synchronized Payment pay(String pnr) {
        log.add("pay " + pnr);
        Booking booking = find(pnr);
        if (booking.status() != BookingStatus.HELD && booking.status() != BookingStatus.DOCUMENTS_PENDING) {
            throw new BookingNotPayable(pnr, booking.status());
        }
        change(pnr, b -> status(b, BookingStatus.TICKETED));
        Fare fare = booking.fare();
        return new Payment(payments.getAndIncrement(), pnr, fare == null ? null : fare.currency(),
                fare == null ? BigDecimal.ZERO : fare.total(), clock.instant());
    }

    /** Отменить бронь: {@code CANCELLED}, версия +1; уже отменённая не меняется. Денег не возвращает. Журнал: {@code cancel <код>}. */
    public synchronized Booking cancel(String pnr) {
        log.add("cancel " + pnr);
        Booking booking = find(pnr);
        if (booking.status() == BookingStatus.CANCELLED) return booking;
        return change(pnr, b -> status(b, BookingStatus.CANCELLED));
    }

    /** Вернуть деньги за бронь — её итог. Каждый вызов — новый возврат. Журнал: {@code refund <код>}. */
    public synchronized Refund refund(String pnr) {
        log.add("refund " + pnr);
        Fare fare = find(pnr).fare();
        return new Refund(refunds.getAndIncrement(), pnr, fare == null ? null : fare.currency(),
                fare == null ? BigDecimal.ZERO : fare.total(), clock.instant());
    }

    /** Пассажир брони по номеру (с 1); нет — {@link PassengerNotFound}. Журнал: {@code passenger <код> <номер>}. */
    public synchronized Passenger passenger(String pnr, int number) {
        log.add("passenger " + pnr + " " + number);
        Booking booking = find(pnr);
        if (number < 1 || number > booking.passengers().size()) throw new PassengerNotFound(pnr, number);
        return booking.passengers().get(number - 1);
    }

    /** Заменить пассажира брони (номер с 1) целиком; версия +1. Журнал: {@code update-passenger <код> <номер>}. */
    public synchronized Booking updatePassenger(String pnr, int number, Passenger passenger) {
        log.add("update-passenger " + pnr + " " + number);
        Booking booking = find(pnr);
        if (number < 1 || number > booking.passengers().size()) throw new PassengerNotFound(pnr, number);
        List<Passenger> list = new ArrayList<>(booking.passengers());
        list.set(number - 1, passenger);
        return change(pnr, b -> new Booking(b.pnr(), b.status(), Tables.copy(list), b.segments(), b.fare(), b.agency(),
                b.commission(), b.created(), b.holdUntil(), b.version()));
    }

    /** Заменить перелёты брони целиком, без проверок; версия +1. Журнал: {@code itinerary <код>}. */
    public synchronized Booking replaceSegments(String pnr, List<Segment> segments) {
        log.add("itinerary " + pnr);
        List<Segment> list = Tables.copy(segments);
        return change(pnr, b -> new Booking(b.pnr(), b.status(), b.passengers(), list, b.fare(), b.agency(),
                b.commission(), b.created(), b.holdUntil(), b.version()));
    }

    /**
     * Ближайший перелёт брони: подтверждённый, с вылетом позже часов ядра; таких нет — пусто.
     * Журнал: {@code next <код>}.
     */
    public synchronized Optional<Segment> next(String pnr) {
        log.add("next " + pnr);
        Instant now = clock.instant();
        return find(pnr).segments().stream()
                .filter(s -> s.status() == SegmentStatus.CONFIRMED && s.departure() != null && s.departure().isAfter(now))
                .min(Comparator.comparing(Segment::departure));
    }

    private Booking find(String pnr) {
        Booking booking = bookings.get(pnr);
        if (booking == null) throw new BookingNotFound(pnr);
        return booking;
    }

    private Booking change(String pnr, java.util.function.UnaryOperator<Booking> edit) {
        Booking old = find(pnr);
        Booking edited = edit.apply(old);
        Booking next = new Booking(edited.pnr(), edited.status(), edited.passengers(), edited.segments(), edited.fare(),
                edited.agency(), edited.commission(), edited.created(), edited.holdUntil(), old.version() + 1);
        bookings.put(pnr, next);
        return next;
    }

    private static Booking status(Booking b, BookingStatus status) {
        return new Booking(b.pnr(), status, b.passengers(), b.segments(), b.fare(), b.agency(), b.commission(),
                b.created(), b.holdUntil(), b.version());
    }

    private String nextPnr() {
        while (true) {
            long n = (pnrs.getAndIncrement() * 0x5DEECE66DL + 0xB) & ((1L << 30) - 1);
            StringBuilder code = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                code.append(LETTERS.charAt((int) (n & 31)));
                n >>>= 5;
            }
            if (!bookings.containsKey(code.toString())) return code.toString();
        }
    }
}
