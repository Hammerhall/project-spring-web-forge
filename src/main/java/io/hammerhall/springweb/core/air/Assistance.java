package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Помощь маломобильным пассажирам: заказ кресла-коляски к рейсу. */
public final class Assistance {

    /** Какая помощь нужна пассажиру. */
    public enum Wheelchair {
        /** Коляска до самолёта: по трапу и по салону пассажир идёт сам. */
        TO_AIRCRAFT,
        /** По трапу пассажир не поднимется — нужен подъёмник; по салону дойдёт сам. */
        UP_STEPS,
        /** Пассажир не ходит: помощь нужна до самого кресла в салоне. */
        TO_SEAT
    }

    /** Заказ помощи: номер, бронь, пассажир (с 1), вид помощи. */
    public record Request(long id, String pnr, int passenger, Wheelchair wheelchair) {}

    private final Set<String> bookings = ConcurrentHashMap.newKeySet();
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(4_001);
    private final CallLog log;

    public Assistance(CallLog log) { this.log = log; }

    /** Для проверки: бронь есть. */
    public Assistance booking(String pnr) { bookings.add(pnr); return this; }

    /** Заказать помощь пассажиру брони; брони нет — {@link BookingNotFound}. Журнал: {@code assist <бронь> <пассажир> <вид>}. */
    public Request request(String pnr, int passenger, Wheelchair wheelchair) {
        log.add("assist " + pnr + " " + passenger + " " + wheelchair);
        if (pnr == null || !bookings.contains(pnr)) throw new BookingNotFound(pnr);
        Request request = new Request(ids.getAndIncrement(), pnr, passenger, wheelchair);
        requests.add(request);
        return request;
    }

    /** Заказы помощи по брони. Журнал: {@code assistance <бронь>}. */
    public List<Request> requests(String pnr) {
        log.add("assistance " + pnr);
        if (pnr == null || !bookings.contains(pnr)) throw new BookingNotFound(pnr);
        return requests.stream().filter(r -> Objects.equals(r.pnr(), pnr)).toList();
    }
}
