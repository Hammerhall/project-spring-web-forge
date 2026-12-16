package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** График смен поддержки и старший дежурной смены. */
public final class ShiftRoster {

    /** Старший смены: имя, линия, внутренний телефонный номер. */
    public record ShiftLead(String name, Line line, String extension) {}

    /**
     * Смена оператора по графику: день недели и часы — по местному времени бренда, которому смена служит (пояс бренда —
     * у {@link Brands}). Если {@code end} раньше {@code start}, смена ночная: кончается на следующий день.
     */
    public record Shift(long operator, String brand, DayOfWeek day, LocalTime start, LocalTime end) {}

    private final List<Shift> shifts = new CopyOnWriteArrayList<>();
    private final CallLog log;
    private volatile ShiftLead lead;

    public ShiftRoster(CallLog log) { this.log = log; }

    /** Для проверки: старший текущей смены. */
    public ShiftRoster put(ShiftLead lead) { this.lead = lead; return this; }

    /** Для проверки: смена в график. */
    public ShiftRoster put(Shift shift) { shifts.add(shift); return this; }

    /** Старший смены как есть; не назначен — {@link IllegalStateException}. */
    public ShiftLead lead() {
        log.add("lead");
        ShiftLead current = lead;
        if (current == null) throw new IllegalStateException("старший смены не назначен");
        return current;
    }

    /** Весь график: по оператору, дню недели и началу смены. */
    public List<Shift> shifts() {
        log.add("shifts");
        return shifts.stream().sorted(ORDER).toList();
    }

    /** Смены одного оператора. */
    public List<Shift> shiftsOf(long operator) {
        log.add("shifts " + operator);
        return shifts.stream().filter(s -> s.operator() == operator).sorted(ORDER).toList();
    }

    private static final Comparator<Shift> ORDER = Comparator.comparingLong(Shift::operator)
            .thenComparing(Shift::day).thenComparing(Shift::start);
}
