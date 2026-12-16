package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Магазин целиком: визитка, города, горячая линия, баннеры главной страницы. */
public final class Store {

    /** Визитка магазина; {@code cities} — в скольких городах работает магазин. */
    public record Profile(String name, String phone, String site, int cities) {}

    /** Город магазина: часовой пояс и возит ли туда курьер. */
    public record City(String name, ZoneId zone, boolean courier) {}

    /**
     * Горячая линия города: телефон и часы работы по местному времени города. {@code closes} раньше {@code opens}
     * — линия работает через полночь; {@code opens == closes} — круглосуточно.
     */
    public record Hotline(String city, String phone, LocalTime opens, LocalTime closes) {}

    /** Баннер акции на главной для платформы ({@code app} или {@code web}). */
    public record Banner(String platform, String title, String text, String link) {}

    private final CallLog log;
    private final Clock clock;
    private volatile Profile profile;
    private final Map<String, City> cities = new ConcurrentHashMap<>();
    private final Map<String, Hotline> hotlines = new ConcurrentHashMap<>();
    private final Map<String, Banner> banners = new ConcurrentHashMap<>();

    public Store(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: визитка, город, горячая линия, баннер. */
    public Store put(Profile p) { profile = p; return this; }
    public Store put(City c) { cities.put(c.name(), c); return this; }
    public Store put(Hotline h) { hotlines.put(h.city(), h); return this; }
    public Store put(Banner b) { banners.put(b.platform(), b); return this; }

    /** Визитка магазина. Журнал: {@code about}. */
    public Profile about() {
        log.add("about");
        Profile p = profile;
        if (p == null) throw new IllegalStateException("визитка магазина не задана");
        return p;
    }

    /** Города магазина по алфавиту. Журнал: {@code cities}. */
    public List<City> cities() {
        log.add("cities");
        return cities.values().stream().sorted(Comparator.comparing(City::name)).toList();
    }

    /** Город по названию (как пишет магазин: «Казань»); нет такого — {@link NotFound} {@code CITY}. Журнал: {@code city Казань}. */
    public City city(String name) {
        log.add("city " + name);
        return city0(name);
    }

    /** Горячая линия города; нет города — {@link NotFound} {@code CITY}. Журнал: {@code hotline Казань}. */
    public Hotline hotline(String city) {
        log.add("hotline " + city);
        return hotline0(city);
    }

    /** Открыта ли линия города сейчас — по часам и поясу города. Журнал: {@code hotline-open Казань}. */
    public boolean hotlineOpen(String city) {
        log.add("hotline-open " + city);
        Hotline h = hotline0(city);
        LocalTime t = clock.instant().atZone(city0(city).zone()).toLocalTime();
        if (h.opens().equals(h.closes())) return true;
        if (h.opens().isBefore(h.closes())) return !t.isBefore(h.opens()) && t.isBefore(h.closes());
        return !t.isBefore(h.opens()) || t.isBefore(h.closes());
    }

    /** Баннер для платформы; нет баннера — {@link NotFound} {@code BANNER}. Журнал: {@code banner app}. */
    public Banner banner(String platform) {
        log.add("banner " + platform);
        Banner b = platform == null ? null : banners.get(platform);
        if (b == null) throw new NotFound(NotFound.Kind.BANNER, platform);
        return b;
    }

    City city0(String name) {
        City c = name == null ? null : cities.get(name);
        if (c == null) throw new NotFound(NotFound.Kind.CITY, name);
        return c;
    }

    private Hotline hotline0(String city) {
        Hotline h = city == null ? null : hotlines.get(city);
        if (h == null) throw new NotFound(NotFound.Kind.CITY, city);
        return h;
    }
}
