package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Служебный проход у выхода на посадку: чьи пропуска действуют и сколько раз через него прошли. */
public final class Checkpoint {

    private final Set<String> passes = ConcurrentHashMap.newKeySet();
    private final AtomicInteger passed = new AtomicInteger();
    private final CallLog log;

    public Checkpoint(CallLog log) { this.log = log; }

    /** Для проверки: выдать пропуск. */
    public Checkpoint issue(String pass) { passes.add(pass); return this; }

    /** Действует ли пропуск; {@code null} — пропуска нет. Журнал: {@code crew-pass <пропуск>}. */
    public boolean valid(String pass) {
        log.add("crew-pass " + pass);
        return pass != null && passes.contains(pass);
    }

    /** Отметить проход. Журнал: {@code passed <запрос>}. */
    public void count(String request) {
        log.add("passed " + request);
        passed.incrementAndGet();
    }

    /** Сколько раз прошли с начала смены. */
    public int passed() { return passed.get(); }
}
