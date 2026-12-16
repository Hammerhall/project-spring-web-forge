package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Торги дома: расписание, условия продажи, выставка перед торгами. */
public final class Sales {

    /** Условия продажи торгов: текст, номер редакции и время последней правки. */
    public record Terms(String sale, String text, long version, Instant updatedAt) {}

    /**
     * Расписание выставки перед торгами: дни открытия и закрытия, часы работы зала, начало торгов. Ядро хранит его
     * как прислали — без проверок.
     */
    public record Preview(LocalDate opens, LocalDate closes, LocalTime dailyFrom, LocalTime dailyTo,
                          LocalDateTime saleStarts) {}

    private final Map<String, Sale> sales = new ConcurrentHashMap<>();
    private final Map<String, Terms> terms = new ConcurrentHashMap<>();
    private final Map<String, Preview> previews = new ConcurrentHashMap<>();
    private final CallLog log;

    public Sales(CallLog log) { this.log = log; }

    /** Для проверки: положить торги. */
    public Sales put(Sale sale) { sales.put(sale.code(), sale); return this; }

    /** Для проверки: условия продажи. */
    public Sales putTerms(Terms t) { terms.put(t.sale(), t); return this; }

    public Sale sale(String code) {
        log.add("sale " + code);
        return find(code);
    }

    /** Торги по кодам — одним обращением; кодов, которых нет, в ответе нет. */
    public Map<String, Sale> sales(Collection<String> codes) {
        log.add("sales " + Lots.join(codes));
        Map<String, Sale> found = new LinkedHashMap<>();
        codes.stream().distinct().sorted().forEach(c -> { Sale s = sales.get(c); if (s != null) found.put(c, s); });
        return found;
    }

    /** Календарь торгов: все торги по времени начала. */
    public List<Sale> calendar() {
        log.add("calendar");
        return sales.values().stream().sorted(Comparator.comparing(Sale::opensAt).thenComparing(Sale::code)).toList();
    }

    /** Условия продажи. Нет торгов — {@link SaleNotFound}. */
    public Terms terms(String code) {
        log.add("terms " + code);
        find(code);
        Terms t = terms.get(code);
        if (t == null) throw new IllegalStateException("условия продажи не заданы: " + code);
        return t;
    }

    /** Записать расписание выставки как есть. Нет торгов — {@link SaleNotFound}. */
    public Preview schedulePreview(String code, Preview preview) {
        log.add("preview-save " + code);
        find(code);
        previews.put(code, preview);
        return preview;
    }

    public Optional<Preview> preview(String code) {
        log.add("preview " + code);
        find(code);
        return Optional.ofNullable(previews.get(code));
    }

    // Для соседних служб ядра — без записи в журнал обращений.

    Sale find(String code) {
        Sale s = code == null ? null : sales.get(code);
        if (s == null) throw new SaleNotFound(code);
        return s;
    }
}
