package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Справочная дома: отделы, дни открытых дверей, тарифы для комитентов, азбука покупателя. Записи — для показа как
 * есть: даты — {@code LocalDate}/{@code LocalTime}, суммы — {@code BigDecimal}.
 */
public final class HouseInfo {

    /** Отдел дома: код ({@code painting}), название, глава отдела. */
    public record Department(String code, String name, String head) {}

    /** День открытых дверей: дата, часы работы и цена экскурсии по запасникам. */
    public record OpenDay(LocalDate date, LocalTime opens, LocalTime closes, BigDecimal tourPrice) {}

    /** Тарифы для комитентов: страховка, съёмка, хранение за день; действуют с даты. */
    public record Tariff(BigDecimal insurance, BigDecimal photography, BigDecimal storagePerDay, LocalDate validFrom) {}

    /** Термин азбуки покупателя. */
    public record Term(String word, String definition) {}

    private final List<Department> departments = new CopyOnWriteArrayList<>();
    private final List<OpenDay> openDays = new CopyOnWriteArrayList<>();
    private final Map<String, Term> terms = new java.util.LinkedHashMap<>();
    private volatile Tariff tariff;
    private final CallLog log;
    private final AuctionClock clock;

    public HouseInfo(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: отдел (порядок отделов — порядок {@code put}). */
    public HouseInfo put(Department d) { departments.add(d); return this; }

    /** Для проверки: день открытых дверей. */
    public HouseInfo put(OpenDay d) { openDays.add(d); return this; }

    /** Для проверки: термин (порядок азбуки — порядок {@code put}). */
    public synchronized HouseInfo put(Term t) { terms.put(t.word().toLowerCase(Locale.ROOT), t); return this; }

    /** Для проверки: тарифы. */
    public HouseInfo put(Tariff t) { this.tariff = t; return this; }

    /** Отделы в порядке дома. */
    public List<Department> departments() {
        log.add("departments");
        return List.copyOf(departments);
    }

    /** Отдел по коду. Нет — {@link UnknownDepartment}. */
    public Department department(String code) {
        log.add("department " + code);
        return departments.stream().filter(d -> d.code().equals(code)).findFirst()
                .orElseThrow(() -> new UnknownDepartment(code));
    }

    /** Ближайший день открытых дверей — сегодня или позже по часам и поясу дома. */
    public OpenDay nextOpenDay() {
        log.add("open-day");
        LocalDate today = LocalDate.ofInstant(clock.now(), clock.zone());
        return openDays.stream().filter(d -> !d.date().isBefore(today)).min(Comparator.comparing(OpenDay::date))
                .orElseThrow(() -> new IllegalStateException("ближайшего дня открытых дверей нет"));
    }

    public Tariff tariff() {
        log.add("tariff");
        if (tariff == null) throw new IllegalStateException("тарифы не заданы");
        return tariff;
    }

    /** Все термины в порядке азбуки. */
    public synchronized List<Term> glossary() {
        log.add("glossary");
        return List.copyOf(terms.values());
    }

    /** Термин по слову, без учёта регистра. Нет — {@link TermNotFound}. */
    public synchronized Term term(String word) {
        log.add("term " + word);
        Term t = word == null ? null : terms.get(word.toLowerCase(Locale.ROOT));
        if (t == null) throw new TermNotFound(word);
        return t;
    }
}
