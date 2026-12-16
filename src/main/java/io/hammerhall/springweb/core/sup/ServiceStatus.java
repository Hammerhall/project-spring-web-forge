package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;

/** Состояние службы одной строкой — для страниц брендов: «отвечаем в штатном режиме». */
public final class ServiceStatus {
    private final CallLog log;
    private volatile String line = "отвечаем в штатном режиме";

    public ServiceStatus(CallLog log) { this.log = log; }

    /** Для проверки: поставить строку состояния. */
    public ServiceStatus put(String line) { this.line = line; return this; }

    /** Строка состояния как есть. */
    public String line() {
        log.add("status-line");
        return line;
    }
}
