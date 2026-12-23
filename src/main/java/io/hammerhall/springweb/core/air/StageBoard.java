package io.hammerhall.springweb.core.air;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Табло выходов: на какой стадии каждый рейс и кому о какой стадии напомнить. */
public final class StageBoard {

    /**
     * Стадия и время, с которого она идёт.
     *
     * @param stage стадия
     * @param since с какого времени, местное
     */
    public record Step(BoardingStage stage, LocalTime since) {}

    /**
     * Рейс на табло.
     *
     * @param flight  номер рейса, {@code "FV3045"}
     * @param gate    выход на посадку
     * @param stage   стадия сейчас
     * @param history пройденные стадии, по порядку
     */
    public record Line(String flight, String gate, BoardingStage stage, List<Step> history) {}

    /**
     * О чём напомнить пассажиру.
     *
     * @param flight номер рейса
     * @param stage  когда рейс дойдёт до этой стадии
     */
    public record Reminder(String flight, BoardingStage stage) {}

    private final Map<String, Line> lines = new LinkedHashMap<>();
    private final List<Reminder> reminders = new ArrayList<>();

    /** Для проверки: рейс на табло; тот же номер — замена. */
    public synchronized StageBoard put(Line line) { lines.put(line.flight(), line); return this; }

    /** Рейс с табло; нет такого — {@link FlightNotFound}. */
    public synchronized Line line(String flight) {
        Line line = lines.get(flight);
        if (line == null) throw new FlightNotFound(flight);
        return line;
    }

    /** Рейсы, которые сейчас на этой стадии, в порядке табло. */
    public synchronized List<Line> at(BoardingStage stage) {
        return lines.values().stream().filter(line -> line.stage() == stage).toList();
    }

    /** Сколько рейсов сейчас на каждой стадии; стадий без рейсов нет. */
    public synchronized Map<BoardingStage, Integer> count() {
        Map<BoardingStage, Integer> count = new EnumMap<>(BoardingStage.class);
        lines.values().forEach(line -> count.merge(line.stage(), 1, Integer::sum));
        return count;
    }

    /** Напомнить, когда рейс дойдёт до стадии. */
    public synchronized void remind(String flight, BoardingStage stage) {
        if (stage == null) throw new IllegalArgumentException("напоминание без стадии: " + flight);
        reminders.add(new Reminder(flight, stage));
    }

    /** Для проверки: все напоминания, по порядку. */
    public synchronized List<Reminder> reminders() { return List.copyOf(reminders); }
}
