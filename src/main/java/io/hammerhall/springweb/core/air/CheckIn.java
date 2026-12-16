package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Регистрация на рейс: время работы стоек и стойки рейса, кто из брони зарегистрирован и на каком месте, выдача
 * посадочного. Место ядро не проверяет: какое передали, такое и записано. Каждый вызов {@link #checkIn} — новый
 * посадочный талон с новым номером.
 */
public final class CheckIn {

    /** Регистрация на рейс: когда открывается и закрывается (моменты), стойки ({@code "A12-A18"}). */
    public record Window(long flight, Instant opens, Instant closes, List<String> counters) {}

    /**
     * Полётный купон билета: билет, бронь и номер пассажира в ней, имя, рейс, дата, откуда, куда, выход и начало
     * посадки — всё, что ляжет в посадочный.
     */
    public record Coupon(String ticket, String pnr, int passenger, String name, String flight, LocalDate date,
                         String from, String to, String gate, Instant boardingTime) {}

    /** Пассажир брони на регистрации: билет, имя, зарегистрирован ли, место (не зарегистрирован — {@code null}). */
    public record Status(String ticket, String name, boolean checkedIn, String seat) {}

    private final Map<Long, Window> windows = new ConcurrentHashMap<>();
    private final Map<String, Coupon> coupons = new ConcurrentHashMap<>();
    private final Map<String, BoardingPass> passes = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(700_001);
    private final AtomicInteger sequence = new AtomicInteger(1);
    private final CallLog log;

    public CheckIn(CallLog log) { this.log = log; }

    /** Для проверки: время регистрации на рейс. */
    public CheckIn put(Window window) { windows.put(window.flight(), window); return this; }

    /** Для проверки: купон билета. */
    public CheckIn put(Coupon coupon) { coupons.put(coupon.ticket(), coupon); return this; }

    /** Время регистрации на рейс; рейса нет — {@link FlightNotFound}. Журнал: {@code checkin-window <рейс>}. */
    public Window window(long flight) {
        log.add("checkin-window " + flight);
        Window window = windows.get(flight);
        if (window == null) throw new FlightNotFound(flight);
        return window;
    }

    /** Пассажиры брони на регистрации, по номеру в брони; брони нет — {@link BookingNotFound}. Журнал: {@code checkin-status <бронь>}. */
    public List<Status> status(String pnr) {
        log.add("checkin-status " + pnr);
        List<Status> found = coupons.values().stream().filter(c -> Objects.equals(c.pnr(), pnr))
                .sorted(Comparator.comparingInt(Coupon::passenger))
                .map(c -> {
                    BoardingPass pass = passes.get(c.ticket());
                    return new Status(c.ticket(), c.name(), pass != null, pass == null ? null : pass.seat());
                })
                .toList();
        if (found.isEmpty()) throw new BookingNotFound(pnr);
        return found;
    }

    /**
     * Зарегистрировать пассажира билета на место {@code seat} и выдать посадочный — каждый раз новый, с новым
     * номером и порядковым номером регистрации; прежний посадочный этого билета больше не числится. Билета нет —
     * {@link TicketNotFound}. Журнал: {@code checkin <билет> <место>}.
     */
    public BoardingPass checkIn(String ticket, String seat) {
        log.add("checkin " + ticket + " " + seat);
        Coupon c = Tables.find(coupons, ticket);
        if (c == null) throw new TicketNotFound(ticket);
        int seq = sequence.getAndIncrement();
        String barcode = String.format("M1%-20sE%-7s%s%s%-8s%03d%-4s%04d", c.name(), c.pnr(), c.from(), c.to(),
                c.flight(), c.date() == null ? 0 : c.date().getDayOfYear(), seat, seq);
        BoardingPass pass = new BoardingPass(ids.getAndIncrement(), c.ticket(), c.pnr(), c.passenger(), c.name(),
                c.flight(), c.date(), c.from(), c.to(), seat, c.gate(), c.boardingTime(), seq, barcode);
        passes.put(ticket, pass);
        return pass;
    }
}
