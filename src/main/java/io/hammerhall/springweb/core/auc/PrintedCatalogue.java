package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Каталог торгов — лоты в порядке каталога, с номерами по каталогу. Номер по каталогу — строка: обычно число
 * («15»); лот, добавленный после печати каталога, получает номер соседа с литерой («15А») и стоит сразу за ним.
 * Данные кладёт проверка.
 */
public final class PrintedCatalogue {

    /**
     * Лот в каталоге торгов.
     *
     * @param sale         код торгов
     * @param number       номер по каталогу: «15», «15А»
     * @param title        название
     * @param estimateLow  эстимейт, нижняя граница
     * @param estimateHigh эстимейт, верхняя граница
     */
    public record Entry(String sale, String number, String title, Money estimateLow, Money estimateHigh) {}

    private final Map<String, List<Entry>> bySale = new ConcurrentHashMap<>();
    private final CallLog log;

    public PrintedCatalogue(CallLog log) { this.log = log; }

    /** Для проверки: положить лот в конец каталога его торгов. */
    public PrintedCatalogue put(Entry entry) {
        bySale.computeIfAbsent(entry.sale(), s -> new CopyOnWriteArrayList<>()).add(entry);
        return this;
    }

    /** Лоты торгов в порядке каталога. Торгов в каталоге нет — {@link SaleNotFound}. */
    public List<Entry> entries(String sale) {
        log.add("catalogue-lots " + sale);
        List<Entry> entries = bySale.get(sale);
        if (entries == null) throw new SaleNotFound(sale);
        return List.copyOf(entries);
    }
}
