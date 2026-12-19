package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Журнал запросов магазина: по строке на запрос к API. Строку составляет и пишет приложение — ядро её не разбирает и
 * не проверяет; проверка читает, что записано.
 */
public final class AccessLog {
    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public AccessLog(CallLog log) { this.log = log; }

    /** Записать строку журнала как есть. Журнал обращений: {@code access-line <строка>}. */
    public void write(String line) {
        log.add("access-line " + line);
        lines.add(line);
    }

    /** Для проверки: все строки по порядку записи. */
    public List<String> lines() { return List.copyOf(lines); }
}
