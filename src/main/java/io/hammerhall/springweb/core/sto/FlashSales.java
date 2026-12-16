package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Флеш-распродажи: товар по особой цене с назначенной минуты, по штуке в руки, пока не кончится. */
public final class FlashSales {

    /**
     * Распродажа: товар, цена, начало и конец, сколько штук было и сколько осталось, {@code version} — растёт с
     * каждой отложенной штукой.
     */
    public record FlashSale(long id, String sku, String title, BigDecimal price, Instant startsAt, Instant endsAt,
                            int total, int left, long version) {}

    /** Отложенная штука: номер, распродажа, покупатель, когда. */
    public record Reservation(long id, long sale, long customer, Instant at) {}

    private final Map<Long, FlashSale> sales = new ConcurrentHashMap<>();
    private final List<Reservation> reservations = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(60_001);
    private final CallLog log;
    private final Clock clock;

    public FlashSales(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить распродажу как есть. */
    public FlashSales put(FlashSale sale) { sales.put(sale.id(), sale); return this; }

    /** Для проверки: все отложенные штуки распродажи. */
    public List<Reservation> reservations(long sale) { return reservations.stream().filter(r -> r.sale() == sale).toList(); }

    /** Распродажа сейчас; нет — {@link NotFound} {@code FLASH_SALE}. Журнал: {@code flash 12}. */
    public FlashSale sale(long id) {
        log.add("flash " + id);
        return sale0(id);
    }

    /**
     * Отложить штуку покупателю — склад резервирует её по-настоящему. По порядку: не началась —
     * {@link FlashSaleNotStarted}; закончилась — {@link FlashSaleOver}; ничего не осталось — {@link SoldOut}; у
     * покупателя уже есть штука — {@link AlreadyReserved}. Журнал: {@code flash-reserve 12 7}.
     */
    public synchronized Reservation reserve(long id, long customer) {
        log.add("flash-reserve " + id + " " + customer);
        FlashSale s = sale0(id);
        Instant now = clock.instant();
        if (now.isBefore(s.startsAt())) throw new FlashSaleNotStarted(id, s.startsAt());
        if (!now.isBefore(s.endsAt())) throw new FlashSaleOver(id, s.endsAt());
        if (s.left() <= 0) throw new SoldOut(id);
        if (reservations.stream().anyMatch(r -> r.sale() == id && r.customer() == customer)) throw new AlreadyReserved(id, customer);
        sales.put(id, new FlashSale(s.id(), s.sku(), s.title(), s.price(), s.startsAt(), s.endsAt(), s.total(), s.left() - 1,
                s.version() + 1));
        Reservation r = new Reservation(ids.getAndIncrement(), id, customer, now);
        reservations.add(r);
        return r;
    }

    private FlashSale sale0(long id) {
        FlashSale s = sales.get(id);
        if (s == null) throw new NotFound(NotFound.Kind.FLASH_SALE, id);
        return s;
    }
}
