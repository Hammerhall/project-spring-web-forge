package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Вещи, принятые домом: карточки, размеры, атрибуция, хранение и свидетельства экспертов. Правки ядро делает как
 * сказано — целой записью, без проверки версии; версию ставит само.
 */
public final class Items {

    /**
     * Вещь: комитент, название, мастер (номер в справочнике и имя, как на этикетке), где сделана, инвентарный номер,
     * отдел.
     */
    public record Item(long id, long consignor, String title, Long maker, String artistName, String madeIn,
                       String inventoryNo, String department) {}

    /** Размеры вещи числами: ширина, высота, глубина ({@code null} — плоская вещь), единица ({@code "см"}). */
    public record Measurements(BigDecimal width, BigDecimal height, BigDecimal depth, String unit) {}

    /**
     * Атрибуция вещи: мастер (имя), уверенность атрибуции ({@code SIGNED}, {@code ATTRIBUTED}, {@code CIRCLE},
     * {@code SCHOOL}, {@code AFTER}; {@code null} — не задана), датировка, происхождение; версия ведёт ядро.
     */
    public record Attribution(long item, String maker, String confidence, String dating, String provenance,
                              long version) {}

    public enum CustodyState { ACCEPTED, IN_SALE, SOLD, RETURNED, UNDER_EXPERTISE, WITHDRAWN_BY_CONSIGNOR }

    /** Вещь на хранении: состояние, лежит ли она в хранилище дома, страховая стоимость. */
    public record Custody(long item, String title, CustodyState state, boolean inVault, Money insuredValue) {}

    private final Map<Long, Item> items = new ConcurrentHashMap<>();
    private final Map<Long, Measurements> measurements = new ConcurrentHashMap<>();
    private final Map<Long, Attribution> attributions = new ConcurrentHashMap<>();
    private final Map<Long, Custody> custody = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, byte[]>> certificates = new ConcurrentHashMap<>();
    private final CallLog log;

    public Items(CallLog log) { this.log = log; }

    /** Для проверки: положить вещь. */
    public Items put(Item item) { items.put(item.id(), item); return this; }

    /** Для проверки: размеры вещи. */
    public Items put(long item, Measurements m) { measurements.put(item, m); return this; }

    /** Для проверки: атрибуция. */
    public Items put(Attribution a) { attributions.put(a.item(), a); return this; }

    /** Для проверки: вещь на хранении. */
    public Items put(Custody c) { custody.put(c.item(), c); return this; }

    /** Для проверки: формат свидетельства эксперта — в порядке дома (порядок {@code put}). */
    public Items putCertificate(long item, String mediaType, byte[] content) {
        certificates.computeIfAbsent(item, i -> java.util.Collections.synchronizedMap(new LinkedHashMap<>()))
                .put(mediaType, content.clone());
        return this;
    }

    /** Вещь по номеру. Нет — {@link ItemNotFound}. */
    public Item item(long id) {
        log.add("item " + id);
        return find(id);
    }

    /** Вещи по номерам — одним обращением; номеров, которых нет, в ответе нет. */
    public Map<Long, Item> byIds(Collection<Long> ids) {
        log.add("items " + Lots.join(ids));
        Map<Long, Item> found = new LinkedHashMap<>();
        ids.stream().distinct().sorted().forEach(id -> { Item i = items.get(id); if (i != null) found.put(id, i); });
        return found;
    }

    /** Вещи комитента по номеру. */
    public List<Item> ofConsignor(long consignor) {
        log.add("items-of-consignor " + consignor);
        return items.values().stream().filter(i -> i.consignor() == consignor).sorted(Comparator.comparingLong(Item::id))
                .toList();
    }

    /** Размеры вещи; не мерили — пусто. Нет вещи — {@link ItemNotFound}. */
    public Optional<Measurements> measurements(long id) {
        log.add("measurements " + id);
        find(id);
        return Optional.ofNullable(measurements.get(id));
    }

    /** Записать размеры вещи. Нет вещи — {@link ItemNotFound}. */
    public Measurements measure(long id, Measurements m) {
        log.add("measure " + id);
        find(id);
        measurements.put(id, m);
        return m;
    }

    /** Атрибуция вещи. Нет вещи или атрибуции — {@link ItemNotFound}. */
    public Attribution attribution(long id) {
        log.add("attribution " + id);
        Attribution a = attributions.get(id);
        if (a == null) throw new ItemNotFound(id);
        return a;
    }

    /** Заменить атрибуцию целиком, без проверки версии; номер вещи — из адреса, версию ставит ядро. */
    public synchronized Attribution saveAttribution(long id, Attribution a) {
        log.add("attribution-save " + id);
        Attribution before = attributions.get(id);
        if (before == null) throw new ItemNotFound(id);
        Attribution next = new Attribution(id, a.maker(), a.confidence(), a.dating(), a.provenance(), before.version() + 1);
        attributions.put(id, next);
        return next;
    }

    /** Вещи на хранении по номеру. */
    public List<Custody> custody() {
        log.add("custody");
        return custody.values().stream().sorted(Comparator.comparingLong(Custody::item)).toList();
    }

    /** Форматы свидетельства вещи (типы содержимого) в порядке дома; свидетельства нет — пусто. */
    public List<String> certificateFormats(long id) {
        log.add("certificate-formats " + id);
        find(id);
        Map<String, byte[]> own = certificates.get(id);
        if (own == null) return List.of();
        synchronized (own) { return List.copyOf(own.keySet()); }
    }

    /** Свидетельство в формате. Нет вещи — {@link ItemNotFound}; нет формата — {@link FormatNotAvailable}. */
    public byte[] certificate(long id, String mediaType) {
        log.add("certificate " + id + " " + mediaType);
        find(id);
        byte[] content = certificates.getOrDefault(id, Map.of()).get(mediaType);
        if (content == null) throw new FormatNotAvailable(id, mediaType);
        return content.clone();
    }

    private Item find(long id) {
        Item i = items.get(id);
        if (i == null) throw new ItemNotFound(id);
        return i;
    }
}
