package io.hammerhall.springweb.core;

import java.util.ArrayList;
import java.util.List;

/** Журнал обращений к ядру. Создаёт и читает проверка; службы ядра только пишут в него. */
public final class CallLog {
    private final List<String> calls = new ArrayList<>();

    public synchronized void add(String call) { calls.add(call); }
    public synchronized List<String> calls() { return List.copyOf(calls); }
    public synchronized long count(String prefix) { return calls.stream().filter(c -> c.startsWith(prefix)).count(); }
}
