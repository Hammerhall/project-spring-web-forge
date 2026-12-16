package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Гарантийные случаи: покупатель описывает поломку и прикладывает снимки. */
public final class Warranty {

    /** Снимок: имя файла, тип содержимого, размер в байтах. */
    public record Photo(String name, String contentType, long size) {}

    /** Гарантийный случай: номер, заказ, товар, приложенные снимки. */
    public record Claim(long id, String order, String sku, List<Photo> photos) {
        public Claim { photos = List.copyOf(photos); }
    }

    private final Map<Long, Claim> cases = new ConcurrentHashMap<>();
    private final CallLog log;

    public Warranty(CallLog log) { this.log = log; }

    /** Для проверки: положить гарантийный случай. */
    public Warranty put(Claim c) { cases.put(c.id(), c); return this; }

    /** Гарантийный случай; нет — {@link NotFound} {@code WARRANTY_CLAIM}. Журнал: {@code warranty 55}. */
    public Claim get(long id) {
        log.add("warranty " + id);
        return case0(id);
    }

    /**
     * Приложить снимок — любой величины: пределов размера ядро не держит. Журнал:
     * {@code warranty-photo 55 crack.jpg 2400000}.
     */
    public synchronized Photo attach(long id, String name, String contentType, byte[] bytes) {
        log.add("warranty-photo " + id + " " + name + " " + bytes.length);
        Claim c = case0(id);
        Photo photo = new Photo(name, contentType, bytes.length);
        List<Photo> photos = new ArrayList<>(c.photos());
        photos.add(photo);
        cases.put(id, new Claim(c.id(), c.order(), c.sku(), photos));
        return photo;
    }

    private Claim case0(long id) {
        Claim c = cases.get(id);
        if (c == null) throw new NotFound(NotFound.Kind.WARRANTY_CLAIM, id);
        return c;
    }
}
