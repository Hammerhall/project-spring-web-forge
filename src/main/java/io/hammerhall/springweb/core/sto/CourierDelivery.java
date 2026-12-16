package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Срок курьерской доставки. Город обслуживает свой склад: склад отгружает заказ сегодня, если он пришёл до отсечки
 * склада по местному времени склада, иначе — завтра; дальше — дни в пути до города. Отдалённый адрес добавляет дни.
 */
public final class CourierDelivery {

    /**
     * Обещание: товар, город, дата доставки, склад, его отсечка и пояс склада.
     */
    public record Promise(String sku, String city, LocalDate deliverOn, String warehouse, LocalTime cutoff, ZoneId warehouseZone) {}

    private record Route(Stock.Warehouse warehouse, int days) {}

    private final Map<String, Route> routes = new ConcurrentHashMap<>();
    private final Map<String, Integer> remote = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Clock clock;

    public CourierDelivery(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: город обслуживает склад, в пути {@code days} дней. */
    public CourierDelivery route(String city, Stock.Warehouse warehouse, int days) { routes.put(city, new Route(warehouse, days)); return this; }

    /** Для проверки: отдалённый адрес (точное совпадение строки) — плюс {@code extraDays}. */
    public CourierDelivery remote(String address, int extraDays) { remote.put(address, extraDays); return this; }

    /**
     * Когда курьер привезёт товар в город по часам ядра; {@code address} — адрес покупателя ({@code null} — не
     * известен). Город не обслуживается — {@link NoDelivery}. Журнал: {@code promise TV-55 Казань}.
     */
    public Promise promise(String sku, String city, String address) {
        log.add("promise " + sku + " " + city);
        Route r = city == null ? null : routes.get(city);
        if (r == null) throw new NoDelivery(city);
        Stock.Warehouse w = r.warehouse();
        ZonedDateTime local = clock.instant().atZone(w.zone());
        LocalDate ship = local.toLocalTime().isBefore(w.cutoff()) ? local.toLocalDate() : local.toLocalDate().plusDays(1);
        int extra = address == null ? 0 : remote.getOrDefault(address, 0);
        return new Promise(sku, city, ship.plusDays(r.days() + extra), w.id(), w.cutoff(), w.zone());
    }
}
