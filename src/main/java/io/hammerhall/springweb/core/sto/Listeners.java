package io.hammerhall.springweb.core.sto;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Слушатели событий по ключу (заказ, предзаказ). Внутреннее устройство служб с подписками. */
final class Listeners<L> {
    private final Map<Long, List<L>> byKey = new ConcurrentHashMap<>();

    Subscription add(long key, L listener, Runnable onCancel) {
        byKey.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(listener);
        AtomicBoolean active = new AtomicBoolean(true);
        return () -> {
            if (active.compareAndSet(true, false)) {
                byKey.getOrDefault(key, List.of()).remove(listener);
                onCancel.run();
            }
        };
    }

    /** Разослать событие. Слушатель, который упал, — не беда ядра: подписку снимает тот, кто подписывался. */
    void each(long key, Consumer<L> action) {
        for (L listener : byKey.getOrDefault(key, List.of())) {
            try {
                action.accept(listener);
            } catch (RuntimeException ignored) {
                // клиент ушёл или слушатель сломан — ядро продолжает рассылку остальным
            }
        }
    }

    int count(long key) { return byKey.getOrDefault(key, List.of()).size(); }
}
