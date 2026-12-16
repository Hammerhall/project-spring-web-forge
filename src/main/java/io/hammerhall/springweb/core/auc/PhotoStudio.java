package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Съёмка дома: снимки вещей в запаснике и снимок лота для каталога. Тип и размер ядро не проверяет — записывает, что
 * прислали. Снимок лота читается кусками ({@link #readLotPhoto}); ядро считает прочитанные байты. Новый снимок лота
 * заменяет прежний и получает новую версию.
 */
public final class PhotoStudio {

    public record Photo(long id, long item, String contentType, long size, String caption, Instant at) {}

    /** Снимок лота: тип, размер в байтах, версия; снимок по ссылке — {@code link}, байтов у ядра нет ({@code size 0}). */
    public record LotPhoto(int lot, String contentType, long size, String link, long version, Instant at) {}

    private record Stored(LotPhoto meta, byte[] bytes) {}

    private final Map<Long, Photo> photos = new ConcurrentHashMap<>();
    private final Map<Integer, Stored> lotPhotos = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final AtomicLong bytesRead = new AtomicLong();
    private final CallLog log;
    private final AuctionClock clock;

    public PhotoStudio(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: сколько байт снимков лотов ядро прочитало всего. */
    public long bytesRead() { return bytesRead.get(); }

    /** Записать снимок вещи с подписью. */
    public Photo storeItemPhoto(long item, String contentType, byte[] content, String caption) {
        log.add("photo-store " + item + " " + contentType + " " + content.length);
        Photo p = new Photo(ids.getAndIncrement(), item, contentType, content.length, caption, clock.now());
        photos.put(p.id(), p);
        return p;
    }

    /** Снимок вещи по номеру, если есть. */
    public Optional<Photo> itemPhoto(long id) {
        log.add("photo " + id);
        return Optional.ofNullable(photos.get(id));
    }

    /** Загрузить снимок лота байтами. Заменяет прежний: версия +1. */
    public LotPhoto uploadLotPhoto(int lot, String contentType, byte[] content) {
        log.add("lot-photo-upload " + lot + " " + contentType + " " + content.length);
        return store(lot, contentType, content.clone(), null);
    }

    /** Снимок лота ссылкой на снимок в сети. Заменяет прежний: версия +1. */
    public LotPhoto linkLotPhoto(int lot, String url) {
        log.add("lot-photo-link " + lot);
        return store(lot, null, new byte[0], url);
    }

    /** Сведения о снимке лота: тип, размер, версия. Дёшево: байтов не читает. Нет — {@link PhotoNotFound}. */
    public LotPhoto lotPhoto(int lot) {
        log.add("lot-photo " + lot);
        return find(lot).meta();
    }

    /**
     * До {@code length} байт снимка с позиции {@code offset}. За концом — сколько есть (за краем — ни одного).
     * Отрицательные позиция или длина — {@link IllegalArgumentException}. Нет снимка — {@link PhotoNotFound}.
     */
    public byte[] readLotPhoto(int lot, long offset, int length) {
        log.add("lot-photo-read " + lot + " " + offset + " " + length);
        if (offset < 0 || length < 0) throw new IllegalArgumentException("позиция и длина — не отрицательные");
        byte[] all = find(lot).bytes();
        int from = (int) Math.min(offset, all.length);
        byte[] part = Arrays.copyOfRange(all, from, (int) Math.min((long) from + length, all.length));
        bytesRead.addAndGet(part.length);
        return part;
    }

    private synchronized LotPhoto store(int lot, String type, byte[] bytes, String link) {
        Stored before = lotPhotos.get(lot);
        LotPhoto meta = new LotPhoto(lot, type, bytes.length, link, before == null ? 1 : before.meta().version() + 1,
                clock.now());
        lotPhotos.put(lot, new Stored(meta, bytes));
        return meta;
    }

    private Stored find(int lot) {
        Stored s = lotPhotos.get(lot);
        if (s == null) throw new PhotoNotFound(lot);
        return s;
    }
}
