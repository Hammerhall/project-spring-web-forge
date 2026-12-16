package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * Пауза между обращениями к чужому сервису. Настоящего сна нет: паузу «проживает» проверка — например, двигает
 * часы на её длину.
 */
public final class Pause {
    private final CallLog log;
    private final Consumer<Duration> onPause;

    /** {@code onPause} — что делает проверка, когда ядро «спит» (например, {@code clock::advance}). */
    public Pause(CallLog log, Consumer<Duration> onPause) { this.log = log; this.onPause = onPause; }

    /** Подождать. Журнал: {@code pause PT5S}. Отрицательная пауза — {@link IllegalArgumentException}. */
    public void pause(Duration duration) {
        log.add("pause " + duration);
        if (duration.isNegative()) throw new IllegalArgumentException("пауза не бывает отрицательной: " + duration);
        onPause.accept(duration);
    }
}
