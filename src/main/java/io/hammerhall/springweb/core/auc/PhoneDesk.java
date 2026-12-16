package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Телефонный стол: ставки по телефону во время торгов ({@link #place}) и заказ линий на торги заранее
 * ({@link #book}). Отказы — исключениями {@link AuctionRefusal}.
 */
public final class PhoneDesk {

    public record PhoneBid(long id, int lot, String client, Money amount) {}

    /** Заказанная линия: торги, лот, клиент, язык звонка, номер телефона. */
    public record LineBooking(long id, String sale, int lot, long client, String language, String phone) {}

    private final Map<Integer, Money> minimumByLot = new ConcurrentHashMap<>();
    private final Set<Integer> withdrawn = ConcurrentHashMap.newKeySet();
    private final Set<String> registered = ConcurrentHashMap.newKeySet();
    private final CallLog log;
    private final AtomicLong ids = new AtomicLong(9001);
    private final Map<Integer, Integer> freeLines = new ConcurrentHashMap<>();
    private final List<LineBooking> bookings = new CopyOnWriteArrayList<>();
    private final AtomicLong bookingIds = new AtomicLong(1);

    public PhoneDesk(CallLog log) { this.log = log; }

    /** Для проверки: лот и наименьшая годная ставка. */
    public PhoneDesk lot(int lot, Money minimum) { minimumByLot.put(lot, minimum); return this; }
    public PhoneDesk withdraw(int lot) { withdrawn.add(lot); return this; }
    public PhoneDesk register(String client) { registered.add(client); return this; }

    /** Для проверки: сколько свободных линий на лот (не задано — ни одной). */
    public PhoneDesk lines(int lot, int free) { freeLines.put(lot, free); return this; }

    /** Для проверки: заказанные линии, как их записало ядро. */
    public List<LineBooking> bookings() { return List.copyOf(bookings); }

    public PhoneBid place(int lot, String client, Money amount) {
        log.add("place " + lot + " " + client + " " + amount);
        Money min = minimumByLot.get(lot);
        if (min == null) throw new LotNotFound(lot);
        if (withdrawn.contains(lot)) throw new LotWithdrawn(lot);
        if (!registered.contains(client)) throw new NotRegistered(client);
        if (amount.isLessThan(min)) throw new BelowIncrement(min);
        return new PhoneBid(ids.getAndIncrement(), lot, client, amount);
    }

    /** Сколько свободных линий на лот. */
    public int freeLines(int lot) {
        log.add("lines " + lot);
        return freeLines.getOrDefault(lot, 0);
    }

    /**
     * Заказать линию на лот: свободных становится на одну меньше. Свободных нет — {@link NoFreeLine}. Остального
     * (торги, состояние лота, регистрация, часы) ядро не проверяет: каждый вызов — новый заказ.
     */
    public synchronized LineBooking book(String sale, int lot, long client, String language, String phone) {
        log.add("line-book " + sale + " " + lot + " " + client);
        int free = freeLines.getOrDefault(lot, 0);
        if (free <= 0) throw new NoFreeLine(lot);
        freeLines.put(lot, free - 1);
        LineBooking b = new LineBooking(bookingIds.getAndIncrement(), sale, lot, client, language, phone);
        bookings.add(b);
        return b;
    }
}
