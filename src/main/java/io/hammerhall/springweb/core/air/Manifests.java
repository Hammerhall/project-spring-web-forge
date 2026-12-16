package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ведомости пассажиров рейсов: кто сейчас в ведомости, журнал перемен ведомости (кого и когда добавили и сняли) и
 * курсор для выгрузки по одному пассажиру. Рейс заводит проверка; рейса нет — {@link FlightNotFound}.
 */
public final class Manifests {

    /** Пассажир в ведомости: билет, фамилия, имя, место, гражданство, документ, дата рождения. */
    public record Entry(String ticket, String surname, String givenName, String seat, String nationality,
                        String document, LocalDate birthDate) {}

    /** Вид перемены ведомости. */
    public enum ChangeKind { ADDED, REMOVED }

    /** Перемена ведомости: номер (с 1, подряд), время по часам ядра, вид, билет. */
    public record Change(long id, Instant at, ChangeKind kind, String ticket) {}

    /**
     * Курсор ведомости: пассажиры по одному, как их отдаёт база. Курсор держит ресурс, пока его не закроют
     * ({@link #close()}); закрытый курсор пассажиров не отдаёт.
     */
    public static final class Cursor implements Iterator<Entry>, AutoCloseable {
        private final long flight;
        private final Iterator<Entry> entries;
        private final int failAfter;
        private final AtomicInteger open;
        private final CallLog log;
        private int served;
        private boolean closed;

        private Cursor(long flight, List<Entry> entries, int failAfter, AtomicInteger open, CallLog log) {
            this.flight = flight; this.entries = entries.iterator(); this.failAfter = failAfter; this.open = open;
            this.log = log;
        }

        @Override public synchronized boolean hasNext() { return !closed && entries.hasNext(); }

        /** Следующий пассажир. Курсор закрыт — {@link IllegalStateException}; связь с базой оборвалась — тоже. */
        @Override public synchronized Entry next() {
            if (closed) throw new IllegalStateException("курсор ведомости закрыт");
            if (!entries.hasNext()) throw new NoSuchElementException();
            if (failAfter >= 0 && served >= failAfter) {
                throw new IllegalStateException("выгрузка ведомости рейса " + flight + " оборвалась");
            }
            served++;
            return entries.next();
        }

        /** Закрыть курсор; повторное закрытие ничего не делает. Журнал (первое): {@code manifest-close <рейс>}. */
        @Override public synchronized void close() {
            if (closed) return;
            closed = true;
            open.decrementAndGet();
            log.add("manifest-close " + flight);
        }

        public synchronized boolean isClosed() { return closed; }
    }

    private static final class Manifest {
        final Map<String, Entry> entries = new LinkedHashMap<>();
        final List<Change> history = new ArrayList<>();
        final AtomicInteger openCursors = new AtomicInteger();
        int failAfter = -1;
    }

    private final Map<Long, Manifest> manifests = new HashMap<>();
    private final CallLog log;
    private final Clock clock;

    public Manifests(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: завести пустую ведомость рейса. */
    public synchronized Manifests create(long flight) {
        manifests.computeIfAbsent(flight, f -> new Manifest());
        return this;
    }

    /** Для проверки: добавить пассажира (тот же билет — замена); перемена {@code ADDED} по часам ядра. */
    public synchronized Manifests add(long flight, Entry entry) {
        Manifest manifest = manifests.computeIfAbsent(flight, f -> new Manifest());
        manifest.entries.put(entry.ticket(), entry);
        manifest.history.add(new Change(manifest.history.size() + 1, clock.instant(), ChangeKind.ADDED, entry.ticket()));
        return this;
    }

    /** Для проверки: снять пассажира; перемена {@code REMOVED} по часам ядра. */
    public synchronized Manifests remove(long flight, String ticket) {
        Manifest manifest = manifest(flight);
        if (manifest.entries.remove(ticket) != null) {
            manifest.history.add(new Change(manifest.history.size() + 1, clock.instant(), ChangeKind.REMOVED, ticket));
        }
        return this;
    }

    /** Для проверки: курсоры рейса обрываются сбоем после {@code entries} пассажиров. */
    public synchronized Manifests failAfter(long flight, int entries) {
        manifest(flight).failAfter = entries;
        return this;
    }

    /** Пассажиры в ведомости сейчас, в порядке добавления. Журнал: {@code manifest <рейс>}. */
    public synchronized List<Entry> passengers(long flight) {
        log.add("manifest " + flight);
        return List.copyOf(manifest(flight).entries.values());
    }

    /** Журнал перемен ведомости, по порядку. Журнал: {@code manifest-history <рейс>}. */
    public synchronized List<Change> history(long flight) {
        log.add("manifest-history " + flight);
        return List.copyOf(manifest(flight).history);
    }

    /**
     * Открыть курсор ведомости. Рейса нет — {@link FlightNotFound} сразу, до первого пассажира.
     * Журнал: {@code manifest-open <рейс>}.
     */
    public synchronized Cursor open(long flight) {
        log.add("manifest-open " + flight);
        Manifest manifest = manifest(flight);
        manifest.openCursors.incrementAndGet();
        return new Cursor(flight, List.copyOf(manifest.entries.values()), manifest.failAfter, manifest.openCursors, log);
    }

    /** Сколько курсоров рейса открыто и не закрыто. */
    public synchronized int openCursors(long flight) {
        Manifest manifest = manifests.get(flight);
        return manifest == null ? 0 : manifest.openCursors.get();
    }

    private Manifest manifest(long flight) {
        Manifest manifest = manifests.get(flight);
        if (manifest == null) throw new FlightNotFound(flight);
        return manifest;
    }
}
