package io.hammerhall.springweb.core.air;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Действие проверки внутри следующего чтения: выборка уже сделана, ответ ещё не отдан. Так проверка подкладывает
 * перемену «между чтением и подпиской». Срабатывает один раз.
 */
final class ReadHook {

    private final AtomicReference<Runnable> next = new AtomicReference<>();

    void set(Runnable action) { next.set(action); }

    void run() {
        Runnable action = next.getAndSet(null);
        if (action != null) action.run();
    }
}
