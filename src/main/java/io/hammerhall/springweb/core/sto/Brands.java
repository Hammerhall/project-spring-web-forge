package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Бренды магазина. */
public final class Brands {

    /** Бренд: короткое имя для адресов ({@code samsung}), название, страна. */
    public record Brand(String slug, String name, String country) {}

    private final Map<String, Brand> brands = new ConcurrentHashMap<>();
    private final CallLog log;

    public Brands(CallLog log) { this.log = log; }

    /** Для проверки: положить бренд. */
    public Brands put(Brand brand) { brands.put(brand.slug(), brand); return this; }

    /** Все бренды по названию. Журнал: {@code brands}. */
    public List<Brand> all() {
        log.add("brands");
        return brands.values().stream().sorted(Comparator.comparing(Brand::name)).toList();
    }

    /** Бренд по короткому имени; нет — {@link NotFound} {@code BRAND}. Журнал: {@code brand samsung}. */
    public Brand brand(String slug) {
        log.add("brand " + slug);
        Brand b = slug == null ? null : brands.get(slug);
        if (b == null) throw new NotFound(NotFound.Kind.BRAND, slug);
        return b;
    }
}
