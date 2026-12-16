package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Операторы поддержки и их табели. */
public final class Operators {

    /** Статус оператора: стажёр, в работе, отошёл, не на смене. */
    public enum OperatorStatus { TRAINEE, ACTIVE, AWAY, OFFLINE }

    /** Оператор: номер, логин, имя, линии, бренды, статус, дата выхода на работу. */
    public record Operator(long id, String login, String name, List<Line> lines, List<String> brands,
                           OperatorStatus status, LocalDate startDate) {
        public Operator {
            lines = List.copyOf(lines);
            brands = List.copyOf(brands);
        }
    }

    /** День табеля: начало и конец смены, перерывы в минутах, сколько заявок решено. */
    public record TimesheetDay(LocalDate date, LocalTime shiftStart, LocalTime shiftEnd, int breakMinutes,
                               int ticketsSolved) {}

    /** Табель оператора за неделю, которая начинается с {@code weekStart}. */
    public record Timesheet(long operator, LocalDate weekStart, List<TimesheetDay> days) {
        public Timesheet { days = List.copyOf(days); }
    }

    private final Map<Long, Operator> operators = new ConcurrentHashMap<>();
    private final Map<Long, Timesheet> timesheets = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(301);
    private final CallLog log;
    private final SupportClock clock;

    public Operators(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить оператора. */
    public Operators put(Operator operator) { operators.put(operator.id(), operator); return this; }

    /** Для проверки: положить табель. */
    public Operators put(Timesheet timesheet) { timesheets.put(timesheet.operator(), timesheet); return this; }

    /** Для проверки: с какого номера заводить новых операторов. */
    public Operators numbersFrom(long next) { ids.set(next); return this; }

    /**
     * Завести оператора: новый номер, статус {@code TRAINEE}, дата выхода — сегодня по часам ядра (UTC). Логин
     * занят — {@link LoginTaken}.
     */
    public Operator hire(String login, String name, List<Line> lines, List<String> brands) {
        log.add("hire " + login);
        synchronized (operators) {
            if (operators.values().stream().anyMatch(o -> o.login().equals(login))) throw new LoginTaken(login);
            Operator operator = new Operator(ids.getAndIncrement(), login, name, lines, brands, OperatorStatus.TRAINEE,
                    LocalDate.ofInstant(clock.now(), ZoneOffset.UTC));
            operators.put(operator.id(), operator);
            return operator;
        }
    }

    /** Оператор по номеру; нет такого — {@link OperatorNotFound}. */
    public Operator operator(long id) {
        log.add("operator " + id);
        return find(id);
    }

    /** Все операторы по номеру. */
    public List<Operator> all() {
        log.add("operators");
        return operators.values().stream().sorted(Comparator.comparingLong(Operator::id)).toList();
    }

    /** Табель оператора за текущую неделю; табеля нет — пустая неделя. Нет оператора — {@link OperatorNotFound}. */
    public Timesheet timesheet(long id) {
        log.add("timesheet " + id);
        find(id);
        Timesheet sheet = timesheets.get(id);
        if (sheet != null) return sheet;
        LocalDate today = LocalDate.ofInstant(clock.now(), ZoneOffset.UTC);
        return new Timesheet(id, today.minusDays(today.getDayOfWeek().getValue() - 1L), List.of());
    }

    private Operator find(long id) {
        Operator operator = operators.get(id);
        if (operator == null) throw new OperatorNotFound(id);
        return operator;
    }
}
