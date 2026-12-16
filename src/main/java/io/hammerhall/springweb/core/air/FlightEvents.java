package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Журнал событий рейсов: выход, посадка, задержка, новое время, вылет, прибытие, багаж. Журнал рейса пишется только
 * в конец, номера событий — с 1, подряд; старые события журнал со временем забывает. Кроме журнала ядро держит
 * снимок рейса ({@link State}) и рассылает каждое новое событие подписчикам рейса.
 *
 * <p>Рейс заводит проверка ({@link #open}); чтение и подписка по рейсу, которого нет, — {@link FlightNotFound}.
 */
public final class FlightEvents {

    /**
     * Снимок рейса после события {@code lastEvent} (0 — событий ещё не было): выход, ожидаемое время, была ли
     * задержка, последний шаг рейса ({@code BOARDING_STARTED} … {@code ARRIVED}, {@code CANCELLED}; {@code null} —
     * шагов не было), лента багажа.
     */
    public record State(long flight, long lastEvent, String gate, Instant expected, boolean delayed,
                        FlightEventKind phase, String belt) {}

    private static final class Journal {
        final List<FlightEvent> events = new ArrayList<>();
        final Listeners<FlightEvent> listeners = new Listeners<>();
        long next = 1;
        State state;
    }

    private final Map<Long, Journal> journals = new HashMap<>();
    private final ReadHook hook = new ReadHook();
    private final Object publishing = new Object();
    private final CallLog log;
    private final Clock clock;

    public FlightEvents(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: завести рейс — выход и ожидаемое время до всяких событий. */
    public synchronized FlightEvents open(long flight, String gate, Instant expected) {
        Journal journal = journals.computeIfAbsent(flight, f -> new Journal());
        journal.state = new State(flight, journal.next - 1, gate, expected, false, null, null);
        return this;
    }

    /**
     * Для проверки: событие рейса. Ложится в конец журнала со следующим номером и временем по часам ядра, меняет
     * снимок, затем уходит подписчикам рейса — в этом же потоке. Незаведённый рейс заводится пустым.
     */
    public FlightEvent publish(long flight, FlightEventKind kind, String value) {
        synchronized (publishing) {
            FlightEvent event;
            Journal journal;
            synchronized (this) {
                journal = journals.computeIfAbsent(flight, f -> new Journal());
                if (journal.state == null) journal.state = new State(flight, 0, null, null, false, null, null);
                event = new FlightEvent(journal.next, flight, kind, value, clock.instant());
                State next = apply(journal.state, event);
                journal.next++;
                journal.events.add(event);
                journal.state = next;
            }
            journal.listeners.send(event);
            return event;
        }
    }

    /** Для проверки: журнал рейса забывает события с номерами до {@code upTo} включительно. */
    public synchronized FlightEvents trim(long flight, long upTo) {
        journal(flight).events.removeIf(e -> e.id() <= upTo);
        return this;
    }

    /**
     * События рейса с номером больше {@code after}, которые журнал ещё помнит, по порядку. Забытые не возвращаются и
     * не отмечаются. Журнал: {@code events <рейс> <после>}.
     */
    public List<FlightEvent> events(long flight, long after) {
        log.add("events " + flight + " " + after);
        List<FlightEvent> found;
        synchronized (this) {
            found = journal(flight).events.stream().filter(e -> e.id() > after).toList();
        }
        hook.run();
        return found;
    }

    /**
     * Номер самого старого события, которое журнал рейса ещё помнит; журнал пуст — номер следующего события.
     * Журнал: {@code events-oldest <рейс>}.
     */
    public synchronized long oldest(long flight) {
        log.add("events-oldest " + flight);
        Journal journal = journal(flight);
        return journal.events.isEmpty() ? journal.next : journal.events.getFirst().id();
    }

    /** Снимок рейса сейчас. Журнал: {@code flight-state <рейс>}. */
    public State state(long flight) {
        log.add("flight-state " + flight);
        State found;
        synchronized (this) { found = journal(flight).state; }
        hook.run();
        return found;
    }

    /**
     * Подписка на новые события рейса (прошлые не присылаются). Журнал: {@code follow events <рейс>}.
     */
    public Subscription subscribe(long flight, Consumer<FlightEvent> listener) {
        log.add("follow events " + flight);
        synchronized (this) { return journal(flight).listeners.add(listener); }
    }

    /** Сколько подписок на рейс открыто сейчас. */
    public synchronized int subscribers(long flight) {
        Journal journal = journals.get(flight);
        return journal == null ? 0 : journal.listeners.size();
    }

    /** Для проверки: действие внутри следующего чтения — выборка сделана, ответ ещё не отдан. */
    public void duringNextRead(Runnable action) { hook.set(action); }

    private Journal journal(long flight) {
        Journal journal = journals.get(flight);
        if (journal == null) throw new FlightNotFound(flight);
        return journal;
    }

    private static State apply(State s, FlightEvent e) {
        return switch (e.kind()) {
            case GATE_CHANGED -> new State(s.flight(), e.id(), e.value(), s.expected(), s.delayed(), s.phase(), s.belt());
            case DELAYED -> new State(s.flight(), e.id(), s.gate(), s.expected(), true, s.phase(), s.belt());
            case RETIMED -> new State(s.flight(), e.id(), s.gate(), Instant.parse(e.value()), s.delayed(), s.phase(),
                    s.belt());
            case BAGGAGE_ON_BELT -> new State(s.flight(), e.id(), s.gate(), s.expected(), s.delayed(), s.phase(),
                    e.value());
            default -> new State(s.flight(), e.id(), s.gate(), s.expected(), s.delayed(), e.kind(), s.belt());
        };
    }
}
