package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Политики SLA брендов: сроки первого ответа и решения по приоритетам. Сроки — в рабочем времени бренда (календарь —
 * у {@link WorkCalendars}).
 */
public final class SlaPolicies {

    /** Сроки для одного приоритета: первый ответ и решение. */
    public record SlaTarget(Duration firstResponse, Duration resolution) {}

    /** Политика бренда: сроки по приоритетам. */
    public record SlaPolicy(String brand, Map<Priority, SlaTarget> targets) {
        public SlaPolicy {
            Map<Priority, SlaTarget> copy = new EnumMap<>(Priority.class);
            copy.putAll(targets);
            targets = Collections.unmodifiableMap(copy);
        }
    }

    private final Map<String, SlaPolicy> policies = new ConcurrentHashMap<>();
    private final CallLog log;

    public SlaPolicies(CallLog log) { this.log = log; }

    /** Для проверки: положить политику. */
    public SlaPolicies put(SlaPolicy policy) { policies.put(policy.brand(), policy); return this; }

    /** Политика бренда; нет — {@link SlaPolicyNotFound}. */
    public SlaPolicy policy(String brand) {
        log.add("sla " + brand);
        SlaPolicy policy = brand == null ? null : policies.get(brand);
        if (policy == null) throw new SlaPolicyNotFound(brand);
        return policy;
    }

    /** Записать политику бренда целиком. Ядро сроки не сверяет между собой: какая пришла, такая и записана. */
    public SlaPolicy save(SlaPolicy policy) {
        log.add("save-sla " + policy.brand());
        policies.put(policy.brand(), policy);
        return policy;
    }
}
