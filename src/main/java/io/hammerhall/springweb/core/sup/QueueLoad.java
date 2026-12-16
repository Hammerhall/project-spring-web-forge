package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Нагрузка очереди: сколько заявок пришло, решено и просрочено. Расчёт дорогой — каждый вызов {@link #load}
 * перебирает факты заново; проверка считает вызовы.
 */
public final class QueueLoad {

    /** Вид факта нагрузки. */
    public enum LoadKind { ARRIVED, SOLVED, OVERDUE }

    /** Нагрузка за отрезок времени. */
    public record Load(int arrived, int solved, int overdue) {}

    private record Fact(String queue, LoadKind kind, Instant at) {}

    private final List<Fact> facts = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public QueueLoad(CallLog log) { this.log = log; }

    /** Для проверки: факт нагрузки очереди в момент {@code at}. */
    public QueueLoad record(String queue, LoadKind kind, Instant at) { facts.add(new Fact(queue, kind, at)); return this; }

    /** Нагрузка очереди с {@code from} включительно до {@code to} не включительно. */
    public Load load(String queue, Instant from, Instant to) {
        log.add("load " + queue + " " + from + " " + to);
        int arrived = 0, solved = 0, overdue = 0;
        for (Fact fact : facts) {
            if (!fact.queue().equals(queue) || fact.at().isBefore(from) || !fact.at().isBefore(to)) continue;
            switch (fact.kind()) {
                case ARRIVED -> arrived++;
                case SOLVED -> solved++;
                case OVERDUE -> overdue++;
            }
        }
        return new Load(arrived, solved, overdue);
    }
}
