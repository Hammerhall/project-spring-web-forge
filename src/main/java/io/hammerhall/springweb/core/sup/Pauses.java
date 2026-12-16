package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Пауза перед повтором — у ядра, а не {@code Thread.sleep}: ядро запоминает, сколько велено ждать, и сразу
 * возвращается. Проверка видит каждую паузу.
 */
public final class Pauses {
    private final List<Duration> taken = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public Pauses(CallLog log) { this.log = log; }

    /** Выждать {@code duration}. В журнал — {@code "pause PT2S"}. */
    public void pause(Duration duration) {
        log.add("pause " + duration);
        taken.add(duration);
    }

    /** Для проверки: все паузы по порядку. */
    public List<Duration> taken() { return List.copyOf(taken); }
}
