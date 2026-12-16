package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Заявки на оценку вещей: от частных владельцев ({@link #request}) и бесплатные — от клиентов дома
 * ({@link #submit}). Ядро записывает каждую заявку как есть; лимит клиента в сутки — данные ({@link #dailyLimit}),
 * считать по нему — не ядру.
 */
public final class Valuations {

    /** Заявка: у частного владельца {@code client} — {@code null}, у клиента дома — его номер. */
    public record Valuation(long id, Long client, String name, String phone, String email, String department,
                            String description, int photos, Instant at) {}

    private final List<Valuation> valuations = new CopyOnWriteArrayList<>();
    private final Map<Long, Integer> limits = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1);
    private volatile int defaultLimit = 3;
    private final CallLog log;
    private final AuctionClock clock;

    public Valuations(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: лимит заявок клиента в сутки. */
    public Valuations limit(long client, int perDay) { limits.put(client, perDay); return this; }

    /** Для проверки: лимит по умолчанию (без настройки — 3). */
    public Valuations defaultLimit(int perDay) { this.defaultLimit = perDay; return this; }

    /** Для проверки: прошлая заявка клиента в заданное время. */
    public Valuations seed(long client, Instant at) {
        valuations.add(new Valuation(ids.getAndIncrement(), client, null, null, null, null, "", 1, at));
        return this;
    }

    /** Для проверки: все заявки, как их записало ядро. */
    public List<Valuation> all() { return List.copyOf(valuations); }

    /** Заявка частного владельца на оценку. */
    public Valuation request(String name, String phone, String email, String department, String description, int photos) {
        log.add("valuation-request " + department);
        Valuation v = new Valuation(ids.getAndIncrement(), null, name, phone, email, department, description, photos,
                clock.now());
        valuations.add(v);
        return v;
    }

    /** Бесплатная оценка для клиента дома. Ядро лимит не проверяет: каждый вызов — новая заявка. */
    public Valuation submit(long client, String description, int photos) {
        log.add("valuation-submit " + client);
        Valuation v = new Valuation(ids.getAndIncrement(), client, null, null, null, null, description, photos,
                clock.now());
        valuations.add(v);
        return v;
    }

    /** Сколько бесплатных заявок клиенту можно в сутки. */
    public int dailyLimit(long client) {
        log.add("valuation-limit " + client);
        return limits.getOrDefault(client, defaultLimit);
    }

    /** Когда клиент присылал заявки — все, по времени. */
    public List<Instant> submissions(long client) {
        log.add("valuation-history " + client);
        return valuations.stream().filter(v -> v.client() != null && v.client() == client).map(Valuation::at)
                .sorted().toList();
    }
}
