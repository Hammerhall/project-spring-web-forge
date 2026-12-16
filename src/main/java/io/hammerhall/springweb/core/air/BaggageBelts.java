package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Ленты выдачи багажа в зале прилёта: какой рейс на какой ленте, когда вышел первый и последний чемодан. Каждая
 * перемена — новая ревизия зала и событие подписчикам.
 */
public final class BaggageBelts {

    /** Лента: номер, рейс, откуда, первый чемодан (ещё не было — {@code null}), последний (ещё идёт — {@code null}). */
    public record Belt(int number, String flight, String from, Instant firstBag, Instant lastBag) {}

    /** Перемена: ревизия зала после неё, номер ленты, лента после перемены ({@code null} — лента освободилась). */
    public record Change(long revision, int number, Belt belt) {}

    private final Map<Integer, Belt> belts = new TreeMap<>();
    private final Listeners<Change> listeners = new Listeners<>();
    private final ReadHook hook = new ReadHook();
    private final Object publishing = new Object();
    private final CallLog log;
    private long revision;

    public BaggageBelts(CallLog log) { this.log = log; }

    /** Для проверки: лента занята рейсом или её данные сменились; ревизия +1, подписчики узнают. */
    public BaggageBelts put(Belt belt) {
        change(belt.number(), belt);
        return this;
    }

    /** Для проверки: лента освободилась; ревизия +1, подписчики узнают. */
    public BaggageBelts clear(int number) {
        change(number, null);
        return this;
    }

    /** Все занятые ленты по номерам. Журнал: {@code belts}. */
    public List<Belt> belts() {
        log.add("belts");
        List<Belt> found;
        synchronized (this) { found = List.copyOf(belts.values()); }
        hook.run();
        return found;
    }

    /** Ревизия зала — номер последней перемены, дёшево; перемен не было — 0. Журнал: {@code revision belts}. */
    public synchronized long revision() {
        log.add("revision belts");
        return revision;
    }

    /** Подписка на перемены лент — в потоке того, кто их сделал, после сохранения. Журнал: {@code follow belts}. */
    public Subscription subscribe(Consumer<Change> listener) {
        log.add("follow belts");
        return listeners.add(listener);
    }

    /** Сколько подписок открыто сейчас. */
    public int subscribers() { return listeners.size(); }

    /** Для проверки: действие внутри следующего чтения — выборка сделана, ответ ещё не отдан. */
    public void duringNextRead(Runnable action) { hook.set(action); }

    private void change(int number, Belt belt) {
        synchronized (publishing) {
            Change change;
            synchronized (this) {
                if (belt == null) belts.remove(number); else belts.put(number, belt);
                change = new Change(++revision, number, belt);
            }
            listeners.send(change);
        }
    }
}
