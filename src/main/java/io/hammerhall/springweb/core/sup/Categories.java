package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Категории обращений: у каждого бренда свои рубрики. */
public final class Categories {

    /** Категория бренда: код, название, приоритет новой заявки по умолчанию, линия, которая её разбирает. */
    public record Category(String brand, String code, String name, Priority defaultPriority, Line line) {}

    private final Map<String, Category> categories = new ConcurrentHashMap<>();
    private final CallLog log;

    public Categories(CallLog log) { this.log = log; }

    /** Для проверки: положить категорию. */
    public Categories put(Category category) { categories.put(key(category.brand(), category.code()), category); return this; }

    /** Категория бренда по коду; нет такой — {@link CategoryNotFound}. */
    public Category category(String brand, String code) {
        log.add("category " + brand + " " + code);
        Category category = categories.get(key(brand, code));
        if (category == null) throw new CategoryNotFound(brand, code);
        return category;
    }

    /** Все категории бренда по коду. */
    public List<Category> ofBrand(String brand) {
        log.add("categories " + brand);
        return categories.values().stream().filter(c -> c.brand().equals(brand))
                .sorted(Comparator.comparing(Category::code)).toList();
    }

    private static String key(String brand, String code) { return brand + "\n" + code; }
}
