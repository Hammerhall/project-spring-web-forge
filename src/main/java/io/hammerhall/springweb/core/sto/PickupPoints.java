package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Пункты выдачи и постаматы — свои и партнёрских сетей. */
public final class PickupPoints {

    /** Вид пункта: магазин, пункт выдачи, постамат, другое. */
    public enum Kind { STORE, PICKUP, LOCKER, OTHER }

    /** Чем можно заплатить на месте: картой, наличными, через СБП. */
    public enum Payment { CARD, CASH, SBP }

    /** Часы работы дня: открытие строго раньше закрытия, иначе — {@link IllegalArgumentException}. */
    public record Hours(LocalTime opens, LocalTime closes) {
        public Hours {
            if (opens == null || closes == null || !opens.isBefore(closes)) {
                throw new IllegalArgumentException("открытие должно быть раньше закрытия: " + opens + "–" + closes);
            }
        }
    }

    /**
     * Пункт: код, город, адрес, вид, часы по дням недели (нет дня — выходной), услуги, оплата на месте, временное
     * объявление ({@code null} — нет), закрыт ли сейчас, {@code version} — растёт с каждой правкой.
     */
    public record PickupPoint(String code, String city, String address, Kind kind, Map<DayOfWeek, Hours> hours,
                              List<String> services, Set<Payment> payments, String notice, boolean closed, long version) {
        public PickupPoint {
            EnumMap<DayOfWeek, Hours> days = new EnumMap<>(DayOfWeek.class);
            if (hours != null) days.putAll(hours);
            hours = Collections.unmodifiableMap(days);
            services = services == null ? List.of() : List.copyOf(services);
            EnumSet<Payment> pay = EnumSet.noneOf(Payment.class);
            if (payments != null) pay.addAll(payments);
            payments = Collections.unmodifiableSet(pay);
        }
    }

    private final Map<String, PickupPoint> points = new TreeMap<>();
    private final CallLog log;

    public PickupPoints(CallLog log) { this.log = log; }

    /** Для проверки: положить пункт как есть, с его версией. */
    public synchronized PickupPoints put(PickupPoint p) { points.put(p.code(), p); return this; }

    /** Пункт по коду; нет — {@link NotFound} {@code PICKUP_POINT}. Журнал: {@code point P-104}. */
    public synchronized PickupPoint point(String code) {
        log.add("point " + code);
        return point0(code);
    }

    /** Пункты города по коду. Журнал: {@code points Казань}. */
    public synchronized List<PickupPoint> inCity(String city) {
        log.add("points " + city);
        return points.values().stream().filter(p -> p.city().equals(city)).toList();
    }

    /** Сколько пунктов в каждом городе: город → число, города по алфавиту. Журнал: {@code point-cities}. */
    public synchronized Map<String, Integer> countByCity() {
        log.add("point-cities");
        Map<String, Integer> out = new TreeMap<>();
        for (PickupPoint p : points.values()) out.merge(p.city(), 1, Integer::sum);
        return out;
    }

    /**
     * Записать пункт целиком (новый или правку) — без сверки версий; версия становится на единицу больше прежней
     * (у нового — 1). Журнал: {@code point-save P-104}.
     */
    public synchronized PickupPoint save(PickupPoint p) {
        log.add("point-save " + p.code());
        PickupPoint old = points.get(p.code());
        PickupPoint saved = new PickupPoint(p.code(), p.city(), p.address(), p.kind(), p.hours(), p.services(),
                p.payments(), p.notice(), p.closed(), old == null ? 1 : old.version() + 1);
        points.put(saved.code(), saved);
        return saved;
    }

    /** Без журнала — для служб ядра. */
    synchronized PickupPoint point0(String code) {
        PickupPoint p = code == null ? null : points.get(code);
        if (p == null) throw new NotFound(NotFound.Kind.PICKUP_POINT, code);
        return p;
    }
}
