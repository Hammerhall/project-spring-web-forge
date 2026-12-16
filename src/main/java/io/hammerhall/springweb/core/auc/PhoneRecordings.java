package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Записи телефонных линий по лотам — для разбора споров о ставках. Запись читается кусками ({@link #read}); ядро
 * считает прочитанные байты. Новая запись лота заменяет прежнюю и получает новую версию.
 */
public final class PhoneRecordings {

    /** Сведения о записи: тип ({@code audio/mpeg}), длина в байтах, версия. */
    public record Recording(String sale, int lot, String contentType, long length, long version) {}

    private record Stored(Recording meta, byte[] bytes) {}

    private final Map<String, Stored> recordings = new ConcurrentHashMap<>();
    private final AtomicLong bytesRead = new AtomicLong();
    private final CallLog log;

    public PhoneRecordings(CallLog log) { this.log = log; }

    /** Для проверки: положить или заменить запись (версия +1). */
    public synchronized PhoneRecordings put(String sale, int lot, String contentType, byte[] content) {
        Stored before = recordings.get(key(sale, lot));
        Recording meta = new Recording(sale, lot, contentType, content.length,
                before == null ? 1 : before.meta().version() + 1);
        recordings.put(key(sale, lot), new Stored(meta, content.clone()));
        return this;
    }

    /** Для проверки: сколько байт записей ядро прочитало всего. */
    public long bytesRead() { return bytesRead.get(); }

    /** Сведения о записи. Дёшево: байтов не читает. Нет — {@link RecordingNotFound}. */
    public Recording recording(String sale, int lot) {
        log.add("recording " + sale + " " + lot);
        return find(sale, lot).meta();
    }

    /**
     * До {@code length} байт записи с позиции {@code offset}. За концом — сколько есть (за краем — ни одного).
     * Отрицательные позиция или длина — {@link IllegalArgumentException}.
     */
    public byte[] read(String sale, int lot, long offset, int length) {
        log.add("recording-read " + sale + " " + lot + " " + offset + " " + length);
        if (offset < 0 || length < 0) throw new IllegalArgumentException("позиция и длина — не отрицательные");
        byte[] all = find(sale, lot).bytes();
        int from = (int) Math.min(offset, all.length);
        byte[] part = Arrays.copyOfRange(all, from, (int) Math.min((long) from + length, all.length));
        bytesRead.addAndGet(part.length);
        return part;
    }

    private Stored find(String sale, int lot) {
        Stored s = recordings.get(key(sale, lot));
        if (s == null) throw new RecordingNotFound(sale, lot);
        return s;
    }

    private static String key(String sale, int lot) { return sale + "/" + lot; }
}
