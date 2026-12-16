package io.hammerhall.springweb.core.air;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Подписчики одной ленты ядра. Каждая подписка — своя запись: один и тот же слушатель можно подписать дважды. */
final class Listeners<T> {

    private static final class Entry<T> {
        final Consumer<? super T> listener;
        final AtomicBoolean closed = new AtomicBoolean();

        Entry(Consumer<? super T> listener) { this.listener = listener; }
    }

    private final List<Entry<T>> entries = new CopyOnWriteArrayList<>();

    Subscription add(Consumer<? super T> listener) {
        if (listener == null) throw new IllegalArgumentException("подписчик не задан");
        Entry<T> entry = new Entry<>(listener);
        entries.add(entry);
        return () -> {
            if (entry.closed.compareAndSet(false, true)) entries.remove(entry);
        };
    }

    /** Разослать событие всем, кто подписан сейчас. Сбой одного подписчика не мешает остальным. */
    void send(T event) {
        for (Entry<T> entry : entries) {
            if (entry.closed.get()) continue;
            try {
                entry.listener.accept(event);
            } catch (RuntimeException ignored) {
                // подписчик сломался — остальные всё равно получают событие
            }
        }
    }

    int size() { return entries.size(); }
}
