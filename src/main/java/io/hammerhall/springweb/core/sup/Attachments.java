package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Вложения клиентов в заявки (журналы приложений, снимки экрана). Ядро читает вложение кусками и считает байты. */
public final class Attachments {

    /** Вложение: заявка, имя файла, тип, размер в байтах. */
    public record Attachment(long ticket, String name, String mediaType, long size) {}

    private record Stored(Attachment attachment, byte[] content) {}

    private final Map<String, Stored> files = new ConcurrentHashMap<>();
    private final AtomicLong bytesRead = new AtomicLong();
    private final CallLog log;

    public Attachments(CallLog log) { this.log = log; }

    /** Для проверки: вложение заявки. */
    public Attachments put(long ticket, String name, String mediaType, byte[] content) {
        files.put(key(ticket, name), new Stored(new Attachment(ticket, name, mediaType, content.length), content.clone()));
        return this;
    }

    /** Сведения о вложении без содержимого; нет такого — {@link AttachmentNotFound}. */
    public Attachment attachment(long ticket, String name) {
        log.add("attachment " + ticket + " " + name);
        return find(ticket, name).attachment();
    }

    /**
     * Кусок вложения: до {@code length} байт с позиции {@code offset} (за концом файла — меньше). {@code offset} вне
     * {@code [0, size]} или отрицательная длина — {@link IllegalArgumentException}.
     */
    public byte[] read(long ticket, String name, long offset, int length) {
        log.add("read " + ticket + " " + name + " " + offset + " " + length);
        byte[] content = find(ticket, name).content();
        if (offset < 0 || offset > content.length || length < 0) {
            throw new IllegalArgumentException("кусок вне вложения: " + offset + "+" + length + " при " + content.length);
        }
        int end = (int) Math.min(content.length, offset + length);
        byte[] piece = Arrays.copyOfRange(content, (int) offset, end);
        bytesRead.addAndGet(piece.length);
        return piece;
    }

    /** Для проверки: сколько байт ядро прочитало всего. */
    public long bytesRead() { return bytesRead.get(); }

    private Stored find(long ticket, String name) {
        Stored stored = files.get(key(ticket, name));
        if (stored == null) throw new AttachmentNotFound(ticket, name);
        return stored;
    }

    private static String key(long ticket, String name) { return ticket + "\n" + name; }
}
