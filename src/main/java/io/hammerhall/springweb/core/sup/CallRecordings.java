package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Записи разговоров операторов с клиентами — «в целях улучшения качества обслуживания». */
public final class CallRecordings {

    /** Запись разговора: тип звука ({@code audio/mpeg}, …), длительность, размер в байтах. */
    public record Recording(long call, String mediaType, Duration duration, long size) {}

    private record Stored(Recording recording, byte[] audio) {}

    private final Map<Long, Stored> recordings = new ConcurrentHashMap<>();
    private final CallLog log;

    public CallRecordings(CallLog log) { this.log = log; }

    /** Для проверки: запись разговора. */
    public CallRecordings put(long call, String mediaType, Duration duration, byte[] audio) {
        recordings.put(call, new Stored(new Recording(call, mediaType, duration, audio.length), audio.clone()));
        return this;
    }

    /** Сведения о записи без звука; нет записи — {@link RecordingNotFound}. */
    public Recording recording(long call) {
        log.add("recording " + call);
        return find(call).recording();
    }

    /** Звук записи целиком (копия). */
    public byte[] audio(long call) {
        log.add("audio " + call);
        return find(call).audio().clone();
    }

    /** Удалить запись; нет записи — {@link RecordingNotFound}. */
    public void delete(long call) {
        log.add("delete-recording " + call);
        if (recordings.remove(call) == null) throw new RecordingNotFound(call);
    }

    private Stored find(long call) {
        Stored stored = recordings.get(call);
        if (stored == null) throw new RecordingNotFound(call);
        return stored;
    }
}
