package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Переоценка каталога — долгая операция: ядро запускает её и сообщает ход. Ход двигает проверка
 * ({@link #progress}, {@link #finish}); сколько хранить итог, ядро не решает.
 */
public final class Repricing {

    /** Состояние операции: идёт, готово. */
    public enum State { RUNNING, DONE }

    /**
     * Операция: номер, состояние, сколько товаров всего и сколько пройдено, сколько переоценено (итог), когда
     * начата и когда закончена ({@code null} — ещё идёт).
     */
    public record Job(long id, State state, int total, int processed, int repriced, Instant startedAt, Instant finishedAt) {}

    private final Map<Long, Job> jobs = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(501);
    private final CallLog log;
    private final Clock clock;
    private volatile int catalogSize;

    public Repricing(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: сколько товаров в каталоге (столько пройдёт операция). */
    public Repricing catalogSize(int size) { catalogSize = size; return this; }

    /** Для проверки: операция прошла {@code processed} товаров. */
    public synchronized Repricing progress(long id, int processed) {
        Job j = job0(id);
        jobs.put(id, new Job(j.id(), j.state(), j.total(), processed, j.repriced(), j.startedAt(), j.finishedAt()));
        return this;
    }

    /** Для проверки: операция закончена сейчас (по часам ядра), переоценено {@code repriced}. */
    public synchronized Repricing finish(long id, int repriced) {
        Job j = job0(id);
        jobs.put(id, new Job(j.id(), State.DONE, j.total(), j.total(), repriced, j.startedAt(), clock.instant()));
        return this;
    }

    /** Запустить переоценку. Журнал: {@code repricing-start}. */
    public Job start() {
        log.add("repricing-start");
        Job j = new Job(ids.getAndIncrement(), State.RUNNING, catalogSize, 0, 0, clock.instant(), null);
        jobs.put(j.id(), j);
        return j;
    }

    /** Операция по номеру — в любом состоянии, сколько бы времени ни прошло; нет — {@link NotFound} {@code JOB}. Журнал: {@code repricing 501}. */
    public Job job(long id) {
        log.add("repricing " + id);
        return job0(id);
    }

    private Job job0(long id) {
        Job j = jobs.get(id);
        if (j == null) throw new NotFound(NotFound.Kind.JOB, id);
        return j;
    }
}
