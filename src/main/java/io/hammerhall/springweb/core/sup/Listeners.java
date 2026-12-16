package io.hammerhall.springweb.core.sup;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Рассылка событий ядра слушателям: по порядку, в котором события случились, и после того, как изменение уже
 * записано. Слушатель, который упал, рассылку не ломает.
 */
final class Listeners<T> {

    private final List<Consumer<T>> listeners = new CopyOnWriteArrayList<>();
    private final Queue<T> pending = new ConcurrentLinkedQueue<>();
    private final Object delivery = new Object();
    private boolean delivering;

    Subscription add(Consumer<T> listener) {
        Consumer<T> own = listener::accept; // своя обёртка: закрытие снимает ровно эту подписку
        listeners.add(own);
        return () -> listeners.remove(own);
    }

    int size() { return listeners.size(); }

    /** Поставить в очередь — под замком того, кто изменил состояние, чтобы порядок был порядком изменений. */
    void enqueue(T event) { pending.add(event); }

    /** Разослать накопленное — уже без замка состояния. */
    void drain() {
        synchronized (delivery) {
            if (delivering) return;
            delivering = true;
            try {
                T event;
                while ((event = pending.poll()) != null) {
                    for (Consumer<T> listener : listeners) {
                        try {
                            listener.accept(event);
                        } catch (RuntimeException ignored) {
                            // слушатель упал — остальные получают событие как обычно
                        }
                    }
                }
            } finally {
                delivering = false;
            }
        }
    }
}
