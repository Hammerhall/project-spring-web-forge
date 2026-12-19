package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * Фоновая работа службы: то, что идёт вне запроса — долгие отчёты, массовые действия над заявками. Работа ставится
 * в очередь {@link #execute}; когда она пойдёт, решает служба, а в проверке — сама проверка ({@link #runAll},
 * {@link #runNext}). Свои потоки для такой работы заводить не нужно.
 *
 * <p>Работы идут по одной, в порядке постановки. Работа, которая упала, другим не мешает: её исключение остаётся
 * в {@link #failures()}.
 */
public final class BackgroundWork implements Executor {

    private final CallLog log;
    private final Queue<Runnable> queue = new ConcurrentLinkedQueue<>();
    private final List<RuntimeException> failures = new CopyOnWriteArrayList<>();
    private final Object running = new Object();

    public BackgroundWork(CallLog log) { this.log = log; }

    /** Поставить работу в очередь: она пойдёт позже, вне текущего запроса. */
    @Override
    public void execute(Runnable work) {
        log.add("background");
        queue.add(Objects.requireNonNull(work, "work"));
    }

    // ================================================================ для проверки

    /** Для проверки: сколько работ ждут своей очереди. */
    public int pending() { return queue.size(); }

    /**
     * Для проверки: выполнить следующую работу в потоке того, кто позвал. Работы нет — {@code false}.
     */
    public boolean runNext() {
        synchronized (running) {
            Runnable work = queue.poll();
            if (work == null) return false;
            try {
                work.run();
            } catch (RuntimeException e) {
                failures.add(e);
            }
            return true;
        }
    }

    /**
     * Для проверки: выполнить все ждущие работы по порядку в потоке того, кто позвал, — и те, что поставлены по ходу.
     * Возвращает, сколько работ выполнено.
     */
    public int runAll() {
        int done = 0;
        while (runNext()) done++;
        return done;
    }

    /** Для проверки: исключения упавших работ, по порядку. */
    public List<RuntimeException> failures() { return new ArrayList<>(failures); }
}
