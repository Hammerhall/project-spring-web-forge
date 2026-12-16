package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Рабочие календари поддержки. Общий календарь центра — рабочая неделя и нерабочие дни (праздники). У бренда — свой
 * часовой пояс (у {@link Brands}), при желании своя рабочая неделя и исключения: особые дни с другими часами или
 * выходные. Календарь бренда для сроков SLA ядро собирает из общего и исключений — это дорого: каждый вызов
 * {@link #calendar} собирает заново, проверка считает вызовы.
 */
public final class WorkCalendars {

    /** Рабочие часы дня по местному времени: {@code start} раньше {@code end}, в пределах одних суток. */
    public record WorkHours(LocalTime start, LocalTime end) {}

    /** Рабочая неделя: часы по дням недели; дня нет — выходной. */
    public record WorkWeek(Map<DayOfWeek, WorkHours> days) {
        public WorkWeek {
            Map<DayOfWeek, WorkHours> copy = new EnumMap<>(DayOfWeek.class);
            copy.putAll(days);
            days = Collections.unmodifiableMap(copy);
        }

        /** С понедельника по пятницу с {@code start} до {@code end}, суббота и воскресенье — выходные. */
        public static WorkWeek weekdays(LocalTime start, LocalTime end) {
            Map<DayOfWeek, WorkHours> days = new EnumMap<>(DayOfWeek.class);
            for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY)) {
                days.put(day, new WorkHours(start, end));
            }
            return new WorkWeek(days);
        }

        /** Часы дня недели; выходной — пусто. */
        public Optional<WorkHours> hours(DayOfWeek day) { return Optional.ofNullable(days.get(day)); }
    }

    /** Нерабочий день общего календаря: дата и название («Новый год»). */
    public record Holiday(LocalDate date, String name) {}

    /** Исключение бренда на дату: другие часы или выходной ({@code hours == null}); {@code note} — пояснение. */
    public record DayException(LocalDate date, WorkHours hours, String note) {}

    /**
     * Календарь бренда для сроков SLA: пояс бренда, рабочая неделя (своя или общая), праздники центра, исключения
     * бренда. Исключение бренда важнее праздника: бренд может работать в праздник.
     */
    public record BusinessCalendar(String brand, ZoneId zone, WorkWeek week, Map<LocalDate, Holiday> holidays,
                                   Map<LocalDate, DayException> exceptions) {
        public BusinessCalendar {
            holidays = Collections.unmodifiableMap(new TreeMap<>(holidays));
            exceptions = Collections.unmodifiableMap(new TreeMap<>(exceptions));
        }

        /** Рабочие часы бренда в дату по местному времени: исключение, иначе праздник (выходной), иначе неделя. */
        public Optional<WorkHours> hoursOn(LocalDate date) {
            DayException exception = exceptions.get(date);
            if (exception != null) return Optional.ofNullable(exception.hours());
            if (holidays.containsKey(date)) return Optional.empty();
            return week.hours(date.getDayOfWeek());
        }
    }

    private final Brands brands;
    private final CallLog log;
    private final Map<LocalDate, Holiday> holidays = new TreeMap<>();
    private final Map<String, Map<LocalDate, DayException>> exceptions = new TreeMap<>();
    private final Map<String, WorkWeek> brandWeeks = new TreeMap<>();
    private WorkWeek centerWeek = WorkWeek.weekdays(LocalTime.of(9, 0), LocalTime.of(18, 0));

    /** Бренды — для пояса бренда; чтение пояса в журнал не пишется. */
    public WorkCalendars(CallLog log, Brands brands) { this.log = log; this.brands = brands; }

    // ---------------------------------------------------------------- для проверки

    /** Для проверки: рабочая неделя центра (по умолчанию — пн–пт, 9:00–18:00). */
    public synchronized WorkCalendars putCenterWeek(WorkWeek week) { centerWeek = week; return this; }

    /** Для проверки: нерабочий день центра. */
    public synchronized WorkCalendars putHoliday(Holiday holiday) { holidays.put(holiday.date(), holiday); return this; }

    /** Для проверки: своя рабочая неделя бренда. */
    public synchronized WorkCalendars putBrandWeek(String brand, WorkWeek week) { brandWeeks.put(brand, week); return this; }

    /** Для проверки: исключение бренда. */
    public synchronized WorkCalendars putException(String brand, DayException exception) {
        exceptions.computeIfAbsent(brand, b -> new TreeMap<>()).put(exception.date(), exception);
        return this;
    }

    // ---------------------------------------------------------------- нерабочие дни центра

    /** Все нерабочие дни центра по дате. */
    public synchronized List<Holiday> holidays() {
        log.add("holidays");
        return List.copyOf(holidays.values());
    }

    /** Нерабочий день по дате; нет такого — {@link HolidayNotFound}. */
    public synchronized Holiday holiday(LocalDate date) {
        log.add("holiday " + date);
        Holiday holiday = holidays.get(date);
        if (holiday == null) throw new HolidayNotFound(date);
        return holiday;
    }

    /** Добавить нерабочий день; уже есть — {@link HolidayExists}. */
    public synchronized Holiday addHoliday(Holiday holiday) {
        log.add("add-holiday " + holiday.date());
        if (holidays.containsKey(holiday.date())) throw new HolidayExists(holiday.date());
        holidays.put(holiday.date(), holiday);
        return holiday;
    }

    /** Заменить нерабочий день {@code date} новым (дата может смениться); нет такого — {@link HolidayNotFound}. */
    public synchronized Holiday replaceHoliday(LocalDate date, Holiday holiday) {
        log.add("replace-holiday " + date);
        if (!holidays.containsKey(date)) throw new HolidayNotFound(date);
        if (!date.equals(holiday.date()) && holidays.containsKey(holiday.date())) throw new HolidayExists(holiday.date());
        holidays.remove(date);
        holidays.put(holiday.date(), holiday);
        return holiday;
    }

    /** Убрать нерабочий день; нет такого — {@link HolidayNotFound}. */
    public synchronized void removeHoliday(LocalDate date) {
        log.add("remove-holiday " + date);
        if (holidays.remove(date) == null) throw new HolidayNotFound(date);
    }

    // ---------------------------------------------------------------- недели и исключения

    /** Рабочая неделя центра. */
    public synchronized WorkWeek centerWeek() {
        log.add("center-week");
        return centerWeek;
    }

    /** Заменить рабочую неделю центра. Ядро часы не проверяет. */
    public synchronized WorkWeek saveCenterWeek(WorkWeek week) {
        log.add("save-center-week");
        centerWeek = week;
        return week;
    }

    /** Заменить свою рабочую неделю бренда; нет бренда — {@link BrandNotFound}. */
    public synchronized WorkWeek saveBrandWeek(String brand, WorkWeek week) {
        log.add("save-brand-week " + brand);
        brands.find(brand);
        brandWeeks.put(brand, week);
        return week;
    }

    /** Исключения бренда по дате. */
    public synchronized List<DayException> exceptions(String brand) {
        log.add("exceptions " + brand);
        brands.find(brand);
        return List.copyOf(exceptions.getOrDefault(brand, Map.of()).values());
    }

    /** Записать исключение бренда на дату (прежнее на ту же дату заменяется). */
    public synchronized DayException saveException(String brand, DayException exception) {
        log.add("save-exception " + brand + " " + exception.date());
        brands.find(brand);
        exceptions.computeIfAbsent(brand, b -> new TreeMap<>()).put(exception.date(), exception);
        return exception;
    }

    /** Убрать исключение бренда; {@code true}, если оно было. */
    public synchronized boolean removeException(String brand, LocalDate date) {
        log.add("remove-exception " + brand + " " + date);
        brands.find(brand);
        Map<LocalDate, DayException> ofBrand = exceptions.get(brand);
        return ofBrand != null && ofBrand.remove(date) != null;
    }

    // ---------------------------------------------------------------- календарь бренда

    /** Собрать календарь бренда для сроков SLA — дорого; нет бренда — {@link BrandNotFound}. */
    public synchronized BusinessCalendar calendar(String brand) {
        log.add("calendar " + brand);
        ZoneId zone = brands.find(brand).zone();
        return new BusinessCalendar(brand, zone, brandWeeks.getOrDefault(brand, centerWeek), holidays,
                exceptions.getOrDefault(brand, Map.of()));
    }
}
