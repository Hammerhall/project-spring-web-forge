package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Специалисты дома и просьбы клиентов перезвонить. Справочник отвечает и по одному ({@link #specialist}), и пачкой
 * ({@link #byIds}); каждое обращение пишется в журнал.
 */
public final class Specialists {

    /**
     * Специалист: имя, отдел, языки; {@code phone} — внутренний телефон, {@code itemsInWork} — вещи в работе
     * (служебное).
     */
    public record Specialist(long id, String name, String department, List<String> languages, String phone,
                             List<String> itemsInWork) {}

    /** Просьба перезвонить: клиент, телефон, о какой вещи, удобное время — как прислал клиент. */
    public record Callback(long id, String client, String phone, String item, String when, Instant at) {}

    private final Map<Long, Specialist> specialists = new ConcurrentHashMap<>();
    private final List<Callback> callbacks = new CopyOnWriteArrayList<>();
    private final AtomicLong callbackIds = new AtomicLong(1);
    private final CallLog log;
    private final AuctionClock clock;

    public Specialists(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить специалиста. */
    public Specialists put(Specialist s) { specialists.put(s.id(), s); return this; }

    /** Для проверки: просьбы перезвонить, как их записало ядро. */
    public List<Callback> callbacks() { return List.copyOf(callbacks); }

    /** Все специалисты по номеру. */
    public List<Specialist> all() {
        log.add("specialists");
        return specialists.values().stream().sorted(Comparator.comparingLong(Specialist::id)).toList();
    }

    /** Специалист по номеру. Нет — {@link SpecialistNotFound}. */
    public Specialist specialist(long id) {
        log.add("specialist " + id);
        Specialist s = specialists.get(id);
        if (s == null) throw new SpecialistNotFound(id);
        return s;
    }

    /** Специалисты по номерам — одним обращением; номеров, которых нет, в ответе нет. */
    public Map<Long, Specialist> byIds(Collection<Long> ids) {
        log.add("specialist-batch " + Lots.join(ids));
        Map<Long, Specialist> found = new LinkedHashMap<>();
        ids.stream().distinct().sorted().forEach(id -> { Specialist s = specialists.get(id); if (s != null) found.put(id, s); });
        return found;
    }

    /** Записать просьбу перезвонить. */
    public Callback requestCallback(String client, String phone, String item, String when) {
        log.add("callback " + client);
        Callback c = new Callback(callbackIds.getAndIncrement(), client, phone, item, when, clock.now());
        callbacks.add(c);
        return c;
    }
}
