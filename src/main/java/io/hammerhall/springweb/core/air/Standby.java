package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Лист ожидания рейса (подсадка): пассажир ждёт, пока ему дадут место или закроют посадку. Каждая перемена
 * состояния пассажира уходит подписчикам рейса.
 */
public final class Standby {

    /** Состояние пассажира на подсадке. */
    public enum Status {
        /** Ждёт. */
        WAITING,
        /** Место дали. */
        SEATED,
        /** Посадку закрыли, места не дали. */
        CLOSED
    }

    /** Пассажир на подсадке: рейс, билет, состояние, место (если дали). */
    public record State(long flight, String ticket, Status status, String seat) {}

    private final Map<Long, Map<String, State>> lists = new HashMap<>();
    private final Map<Long, Listeners<State>> listeners = new HashMap<>();
    private final ReadHook hook = new ReadHook();
    private final Object publishing = new Object();
    private final CallLog log;

    public Standby(CallLog log) { this.log = log; }

    /** Для проверки: пассажир билета встаёт в лист ожидания рейса. */
    public synchronized Standby add(long flight, String ticket) {
        lists.computeIfAbsent(flight, f -> new LinkedHashMap<>()).put(ticket, new State(flight, ticket, Status.WAITING, null));
        return this;
    }

    /** Для проверки: пассажиру дали место; подписчики рейса узнают. */
    public Standby seat(long flight, String ticket, String seat) {
        send(flight, List.of(new State(flight, ticket, Status.SEATED, seat)));
        return this;
    }

    /** Для проверки: посадку закрыли — все, кто ещё ждёт, получают {@code CLOSED}; подписчики рейса узнают о каждом. */
    public Standby close(long flight) {
        List<State> closed;
        synchronized (this) {
            closed = lists.getOrDefault(flight, Map.of()).values().stream()
                    .filter(s -> s.status() == Status.WAITING)
                    .map(s -> new State(flight, s.ticket(), Status.CLOSED, null)).toList();
        }
        send(flight, closed);
        return this;
    }

    /** Состояние пассажира; его нет в листе — {@link NotOnStandby}. Журнал: {@code standby <рейс> <билет>}. */
    public State state(long flight, String ticket) {
        log.add("standby " + flight + " " + ticket);
        State found;
        synchronized (this) {
            found = Tables.find(lists.getOrDefault(flight, Map.of()), ticket);
            if (found == null) throw new NotOnStandby(flight, ticket);
        }
        hook.run();
        return found;
    }

    /**
     * Подписка на перемены листа ожидания рейса — в потоке того, кто их сделал, после сохранения.
     * Журнал: {@code follow standby <рейс>}.
     */
    public synchronized Subscription subscribe(long flight, Consumer<State> listener) {
        log.add("follow standby " + flight);
        return listeners.computeIfAbsent(flight, f -> new Listeners<>()).add(listener);
    }

    /** Сколько подписок на рейс открыто сейчас. */
    public synchronized int subscribers(long flight) {
        Listeners<State> list = listeners.get(flight);
        return list == null ? 0 : list.size();
    }

    /** Для проверки: действие внутри следующего чтения — состояние прочитано, ответ ещё не отдан. */
    public void duringNextRead(Runnable action) { hook.set(action); }

    private void send(long flight, List<State> states) {
        synchronized (publishing) {
            Listeners<State> list;
            synchronized (this) {
                Map<String, State> onFlight = lists.computeIfAbsent(flight, f -> new LinkedHashMap<>());
                for (State s : states) onFlight.put(s.ticket(), s);
                list = listeners.computeIfAbsent(flight, f -> new Listeners<>());
            }
            for (State s : states) list.send(s);
        }
    }
}
