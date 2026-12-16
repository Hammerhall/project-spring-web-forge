package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Журнал запросов к API поддержки и номера запросов, которые выдаёт ядро. */
public final class RequestJournal {

    /** Строка журнала: номер запроса, метод, путь, статус ответа, время записи. */
    public record RequestEntry(String requestId, String method, String path, int status, Instant at) {}

    private final List<RequestEntry> entries = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final SupportClock clock;

    public RequestJournal(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: с какого номера выдавать. */
    public RequestJournal numbersFrom(long next) { ids.set(next); return this; }

    /** Новый номер запроса: {@code REQ-000001}, {@code REQ-000002}, … */
    public String nextId() {
        log.add("request-id");
        return "REQ-%06d".formatted(ids.getAndIncrement());
    }

    /** Записать запрос в журнал. */
    public RequestEntry record(String requestId, String method, String path, int status) {
        log.add("journal " + requestId);
        RequestEntry entry = new RequestEntry(requestId, method, path, status, clock.now());
        entries.add(entry);
        return entry;
    }

    /** Для проверки: журнал по порядку записи. */
    public List<RequestEntry> entries() { return List.copyOf(entries); }
}
