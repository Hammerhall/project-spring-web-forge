package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Лётное поле аэропорта сейчас: открыта ли полоса и какие рейсы задержаны. */
public final class Airfield {

    /** Задержанный рейс: номер, куда, время по расписанию и ожидаемое (местные), причина. */
    public record Delay(String flight, String destination, LocalTime scheduled, LocalTime expected, String reason) {}

    private final Map<String, Delay> delays = new ConcurrentHashMap<>();
    private volatile boolean runwayOpen = true;
    private final CallLog log;

    /** Полоса открыта, задержек нет. */
    public Airfield(CallLog log) { this.log = log; }

    /** Для проверки: открыть полосу. */
    public Airfield openRunway() { runwayOpen = true; return this; }

    /** Для проверки: закрыть полосу (туман, чистка снега). */
    public Airfield closeRunway() { runwayOpen = false; return this; }

    /** Для проверки: рейс задержан (тот же рейс — замена). */
    public Airfield delay(Delay delay) { delays.put(delay.flight(), delay); return this; }

    /** Для проверки: задержка рейса снята. */
    public Airfield clear(String flight) { delays.remove(flight); return this; }

    /** Открыта ли полоса. Журнал: {@code runway}. */
    public boolean runwayOpen() {
        log.add("runway");
        return runwayOpen;
    }

    /** Задержанные сейчас рейсы по времени расписания; задержек нет — пустой список. Журнал: {@code delays}. */
    public List<Delay> delays() {
        log.add("delays");
        return delays.values().stream()
                .sorted(Comparator.comparing(Delay::scheduled, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Delay::flight, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
}
