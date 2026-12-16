package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Остатки товаров по местам хранения. Место — склад ({@link Warehouse}, {@code msk-1}) или пункт выдачи
 * ({@code P-104}): у каждого свой остаток. Заказы резервируют товар; в наличии — остаток минус резерв.
 */
public final class Stock {

    /** Склад: город, пояс и отсечка — до какого местного времени склад отгружает заказы сегодня. */
    public record Warehouse(String id, String city, ZoneId zone, LocalTime cutoff) {}

    /**
     * Остаток товара в месте: сколько лежит ({@code onHand}), сколько из этого под заказами ({@code reserved}).
     * {@code version} растёт с каждым изменением остатка или резерва.
     */
    public record Level(String location, String sku, int onHand, int reserved, long version) {
        /** В наличии: лежит минус резерв. */
        public int available() { return onHand - reserved; }
    }

    private record Key(String location, String sku) {}

    private final Map<Key, Level> levels = new TreeMap<>(Comparator.comparing(Key::location).thenComparing(Key::sku));
    private final Map<String, Warehouse> warehouses = new TreeMap<>();
    private final CallLog log;
    private long revision;

    public Stock(CallLog log) { this.log = log; }

    /** Для проверки: склад. */
    public synchronized Stock put(Warehouse w) { warehouses.put(w.id(), w); return this; }

    /** Для проверки: сколько товара лежит в месте (резерв сохраняется). */
    public synchronized Stock put(String location, String sku, int onHand) {
        Level l = level0(location, sku);
        store(new Level(location, sku, onHand, l.reserved(), l.version() + 1));
        return this;
    }

    /** Склад по номеру; нет — {@link NotFound} {@code WAREHOUSE}. Журнал: {@code warehouse msk-1}. */
    public synchronized Warehouse warehouse(String id) {
        log.add("warehouse " + id);
        Warehouse w = warehouses.get(id);
        if (w == null) throw new NotFound(NotFound.Kind.WAREHOUSE, id);
        return w;
    }

    /** Остаток товара в месте; товара там не было — нули и версия 0. Журнал: {@code stock msk-1 TV-55}. */
    public synchronized Level level(String location, String sku) {
        log.add("stock " + location + " " + sku);
        return level0(location, sku);
    }

    /**
     * Пересчёт: теперь лежит {@code onHand} — без сверки версий. Меньше резерва — {@link BelowReserved}, меньше нуля —
     * {@link IllegalArgumentException}. Журнал: {@code stock-set msk-1 TV-55 12}.
     */
    public synchronized Level set(String location, String sku, int onHand) {
        log.add("stock-set " + location + " " + sku + " " + onHand);
        if (onHand < 0) throw new IllegalArgumentException("остаток не бывает отрицательным: " + onHand);
        Level l = level0(location, sku);
        if (onHand < l.reserved()) throw new BelowReserved(location, sku, l.reserved());
        return store(new Level(location, sku, onHand, l.reserved(), l.version() + 1));
    }

    /**
     * Зарезервировать {@code quantity} штук. Не хватает в наличии — {@link OutOfStock}; не больше нуля —
     * {@link IllegalArgumentException}. Журнал: {@code reserve P-104 TV-55 2}.
     */
    public synchronized Level reserve(String location, String sku, int quantity) {
        log.add("reserve " + location + " " + sku + " " + quantity);
        if (quantity <= 0) throw new IllegalArgumentException("резерв — от одной штуки: " + quantity);
        Level l = level0(location, sku);
        if (l.available() < quantity) throw new OutOfStock(sku, location, quantity, l.available());
        return store(new Level(location, sku, l.onHand(), l.reserved() + quantity, l.version() + 1));
    }

    /**
     * Снять резерв с {@code quantity} штук. Больше, чем зарезервировано, или не больше нуля —
     * {@link IllegalArgumentException}. Журнал: {@code release P-104 TV-55 1}.
     */
    public synchronized Level release(String location, String sku, int quantity) {
        log.add("release " + location + " " + sku + " " + quantity);
        Level l = level0(location, sku);
        if (quantity <= 0 || quantity > l.reserved()) {
            throw new IllegalArgumentException("снять можно от 1 до " + l.reserved() + " шт., а не " + quantity);
        }
        return store(new Level(location, sku, l.onHand(), l.reserved() - quantity, l.version() + 1));
    }

    /** Остатки товара во всех местах, где он есть, по месту. Журнал: {@code levels TV-55}. */
    public synchronized List<Level> levels(String sku) {
        log.add("levels " + sku);
        return levels.values().stream().filter(l -> l.sku().equals(sku)).toList();
    }

    /** Остатки нескольких товаров во всех местах — одним обращением; товар без остатков — пустой список. Журнал: {@code levels-batch TV-55,PH-12}. */
    public synchronized Map<String, List<Level>> levels(Collection<String> skus) {
        log.add("levels-batch " + String.join(",", skus));
        Map<String, List<Level>> out = new LinkedHashMap<>();
        for (String sku : skus) out.putIfAbsent(sku, levels.values().stream().filter(l -> l.sku().equals(sku)).toList());
        return out;
    }

    /** Сколько товара в наличии в месте. Журнал: {@code available P-104 TV-55}. */
    public synchronized int available(String location, String sku) {
        log.add("available " + location + " " + sku);
        return level0(location, sku).available();
    }

    /** Сколько в наличии в месте у нескольких товаров — одним обращением. Журнал: {@code available-batch P-104 TV-55,PH-12}. */
    public synchronized Map<String, Integer> available(String location, Collection<String> skus) {
        log.add("available-batch " + location + " " + String.join(",", skus));
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String sku : skus) out.putIfAbsent(sku, level0(location, sku).available());
        return out;
    }

    /** Сколько товара в наличии на складах города (пункты выдачи не считаются). Журнал: {@code in-city Казань TV-55}. */
    public synchronized int inCity(String city, String sku) {
        log.add("in-city " + city + " " + sku);
        return warehouses.values().stream().filter(w -> w.city().equals(city))
                .mapToInt(w -> level0(w.id(), sku).available()).sum();
    }

    /** Номер последнего изменения остатков (любого места и товара). Дёшево. Журнал: {@code stock-revision}. */
    public synchronized long revision() {
        log.add("stock-revision");
        return revision;
    }

    /** Без журнала — для служб ядра: в наличии по всей сети. */
    synchronized int availableEverywhere(String sku) {
        return levels.values().stream().filter(l -> l.sku().equals(sku)).mapToInt(Level::available).sum();
    }

    private Level level0(String location, String sku) {
        Level l = levels.get(new Key(location, sku));
        return l != null ? l : new Level(location, sku, 0, 0, 0);
    }

    private Level store(Level l) {
        levels.put(new Key(l.location(), l.sku()), l);
        revision++;
        return l;
    }
}
