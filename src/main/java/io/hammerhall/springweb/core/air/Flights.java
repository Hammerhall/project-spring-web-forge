package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Рейсы авиакомпании: поиск по номеру в ядре и по коду с датой, вылеты аэропорта, рейсы терминала, перенос времени
 * вылета. Каждая перемена рейса — новая версия рейса и событие {@link Change} подписчикам.
 *
 * <p>Отказы поиска по номеру в ядре: рейса нет — {@link FlightNotFound}; снят из расписания — {@link FlightRemoved};
 * перенумерован — {@link FlightRenumbered} с новым номером. Отменённый рейс — не отказ: он находится, его статус
 * {@link FlightStatus#CANCELLED}.
 */
public final class Flights {

    /**
     * Перемена рейса: порядковый номер перемены (по всем рейсам), рейс после перемены, снят ли он из расписания.
     */
    public record Change(long seq, Flight flight, boolean removed) {}

    private static final Comparator<Flight> BY_DEPARTURE = Comparator
            .comparing(Flight::departure, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingLong(Flight::id);

    private final Map<Long, Flight> flights = new HashMap<>();
    private final Map<Long, Long> renumbered = new HashMap<>();
    private final Set<Long> removed = new HashSet<>();
    private final Listeners<Change> listeners = new Listeners<>();
    private final ReadHook hook = new ReadHook();
    private final Object publishing = new Object();
    private final CallLog log;
    private long seq;

    public Flights(CallLog log) { this.log = log; }

    /**
     * Для проверки: положить или заменить рейс. Версию ставит ядро: новый рейс — 1, каждая замена — +1 (версия из
     * записи не читается). Подписчики узнают о перемене.
     */
    public Flights put(Flight flight) {
        synchronized (publishing) {
            Change change;
            synchronized (this) {
                Flight old = flights.get(flight.id());
                Flight stored = flight.withVersion(old == null ? 1 : old.version() + 1);
                flights.put(stored.id(), stored);
                removed.remove(stored.id());
                change = new Change(++seq, stored, false);
            }
            listeners.send(change);
        }
        return this;
    }

    /** Для проверки: снять рейс из расписания; версия +1, подписчики узнают о перемене. */
    public Flights remove(long id) {
        synchronized (publishing) {
            Change change;
            synchronized (this) {
                Flight old = flights.get(id);
                if (old == null) throw new FlightNotFound(id);
                Flight stored = old.withVersion(old.version() + 1);
                flights.put(id, stored);
                removed.add(id);
                change = new Change(++seq, stored, true);
            }
            listeners.send(change);
        }
        return this;
    }

    /** Для проверки: рейс {@code id} перенумерован в {@code newId}. Рейс с новым номером кладётся отдельно. */
    public synchronized Flights renumber(long id, long newId) {
        renumbered.put(id, newId);
        return this;
    }

    /** Рейс по номеру в ядре. Журнал: {@code flight <номер>}. */
    public Flight flight(long id) {
        log.add("flight " + id);
        Flight found;
        synchronized (this) { found = live(id); }
        hook.run();
        return found;
    }

    /**
     * Рейс по коду перевозчика, номеру и дате вылета; код сравнивается как есть ({@code "su"} — не {@code "SU"}).
     * Нет — {@link FlightNotFound}. Журнал: {@code flight-number <перевозчик> <номер> <дата>}.
     */
    public Flight flight(String carrier, int number, LocalDate date) {
        log.add("flight-number " + carrier + " " + number + " " + date);
        Flight found;
        synchronized (this) {
            found = flights.values().stream()
                    .filter(f -> !removed.contains(f.id()) && !renumbered.containsKey(f.id()))
                    .filter(f -> Objects.equals(f.carrier(), carrier) && f.number() == number
                            && Objects.equals(f.date(), date))
                    .findFirst()
                    .orElseThrow(() -> new FlightNotFound(carrier + " " + number + " " + date));
        }
        hook.run();
        return found;
    }

    /**
     * Рейсы из аэропорта с датой вылета {@code date}, по времени вылета; отменённые — тоже, снятые — нет.
     * Журнал: {@code flights-from <аэропорт> <дата>}.
     */
    public List<Flight> departures(String airport, LocalDate date) {
        log.add("flights-from " + airport + " " + date);
        List<Flight> found;
        synchronized (this) {
            found = current().filter(f -> Objects.equals(f.origin(), airport) && Objects.equals(f.date(), date))
                    .sorted(BY_DEPARTURE).toList();
        }
        hook.run();
        return found;
    }

    /**
     * Все рейсы, вылетающие из терминала аэропорта, по времени вылета, — без отбора по часам; отменённые — тоже,
     * снятые — нет. Журнал: {@code terminal <аэропорт> <терминал>}.
     */
    public List<Flight> terminal(String airport, String terminal) {
        log.add("terminal " + airport + " " + terminal);
        List<Flight> found;
        synchronized (this) {
            found = current().filter(f -> Objects.equals(f.origin(), airport) && Objects.equals(f.terminal(), terminal))
                    .sorted(BY_DEPARTURE).toList();
        }
        hook.run();
        return found;
    }

    /**
     * Версия рейса — дёшево, сам рейс не читается; снятый или перенумерованный рейс версию тоже отдаёт. Рейса не было
     * — {@link FlightNotFound}. Журнал: {@code revision flight <номер>}.
     */
    public synchronized long revision(long id) {
        log.add("revision flight " + id);
        Flight flight = flights.get(id);
        if (flight == null) throw new FlightNotFound(id);
        return flight.version();
    }

    /**
     * Новое ожидаемое время вылета: прилёт сдвигается на столько же; статус — {@code DELAYED}, если вылет позже
     * расписания, иначе {@code SCHEDULED} (у отменённого рейса статус не меняется); версия +1. Пассажирам рейса
     * уходит СМС о новом времени. Каждый вызов — перенос и СМС. Журнал: {@code retime <номер> <время>}, затем
     * {@code sms <номер>}.
     */
    public Flight retime(long id, Instant newDeparture) {
        log.add("retime " + id + " " + newDeparture);
        if (newDeparture == null) throw new IllegalArgumentException("новое время вылета не задано");
        Flight next;
        synchronized (publishing) {
            Change change;
            synchronized (this) {
                Flight flight = live(id);
                Instant was = flight.expectedDeparture() != null ? flight.expectedDeparture() : flight.departure();
                Instant arrival = flight.expectedArrival() != null ? flight.expectedArrival() : flight.arrival();
                Duration shift = Duration.between(was, newDeparture);
                FlightStatus status = flight.status() == FlightStatus.CANCELLED ? FlightStatus.CANCELLED
                        : newDeparture.isAfter(flight.departure()) ? FlightStatus.DELAYED : FlightStatus.SCHEDULED;
                next = flight.withExpected(newDeparture, arrival == null ? null : arrival.plus(shift))
                        .withStatus(status).withVersion(flight.version() + 1);
                flights.put(id, next);
                change = new Change(++seq, next, false);
            }
            listeners.send(change);
        }
        log.add("sms " + id);
        return next;
    }

    /**
     * Подписка на перемены всех рейсов: подписчик получает {@link Change} в потоке того, кто изменил рейс, после того
     * как перемена сохранена. Журнал: {@code follow flights}.
     */
    public Subscription subscribe(Consumer<Change> listener) {
        log.add("follow flights");
        return listeners.add(listener);
    }

    /** Сколько подписок открыто сейчас. */
    public int subscribers() { return listeners.size(); }

    /** Для проверки: действие внутри следующего чтения — выборка сделана, ответ ещё не отдан. */
    public void duringNextRead(Runnable action) { hook.set(action); }

    private java.util.stream.Stream<Flight> current() {
        return flights.values().stream().filter(f -> !removed.contains(f.id()) && !renumbered.containsKey(f.id()));
    }

    private Flight live(long id) {
        Long moved = renumbered.get(id);
        if (moved != null) throw new FlightRenumbered(id, moved);
        Flight flight = flights.get(id);
        if (flight == null) throw new FlightNotFound(id);
        if (removed.contains(id)) throw new FlightRemoved(id);
        return flight;
    }
}
