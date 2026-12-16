package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Бренды, которые обслуживает служба. */
public final class Brands {

    /**
     * Бренд: код, название, часовой пояс (по нему — рабочие часы и границы дней), язык по умолчанию (тег языка:
     * {@code ru}, {@code en}, {@code kk}), версия API интеграции, которую бренд закрепил при подключении.
     */
    public record Brand(String code, String name, ZoneId zone, String language, int apiVersion) {}

    private final Map<String, Brand> brands = new ConcurrentHashMap<>();
    private final CallLog log;

    public Brands(CallLog log) { this.log = log; }

    /** Для проверки: положить бренд. */
    public Brands put(Brand brand) { brands.put(brand.code(), brand); return this; }

    /** Бренд по коду; нет такого — {@link BrandNotFound}. */
    public Brand brand(String code) {
        log.add("brand " + code);
        return find(code);
    }

    /** Все бренды по коду. */
    public List<Brand> all() {
        log.add("brands");
        return brands.values().stream().sorted(Comparator.comparing(Brand::code)).toList();
    }

    /** Без записи в журнал — для других служб ядра. */
    Brand find(String code) {
        Brand brand = code == null ? null : brands.get(code);
        if (brand == null) throw new BrandNotFound(code);
        return brand;
    }
}
