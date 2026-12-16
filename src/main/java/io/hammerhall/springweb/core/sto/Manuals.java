package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Инструкции к товарам (PDF). Ядро читает файл кусками и считает прочитанные байты. */
public final class Manuals {

    private final Map<String, byte[]> files = new ConcurrentHashMap<>();
    private final AtomicLong bytesRead = new AtomicLong();
    private final CallLog log;

    public Manuals(CallLog log) { this.log = log; }

    /** Для проверки: файл инструкции. */
    public Manuals put(String sku, byte[] pdf) { files.put(sku, pdf.clone()); return this; }

    /** Для проверки: сколько байт ядро прочитало за всё время. */
    public long bytesRead() { return bytesRead.get(); }

    /** Длина файла в байтах; нет инструкции — {@link NotFound} {@code MANUAL}. Журнал: {@code manual-size VC-200}. */
    public long size(String sku) {
        log.add("manual-size " + sku);
        return file(sku).length;
    }

    /**
     * Прочитать {@code length} байт с позиции {@code offset}. Кусок должен лежать внутри файла, длина — больше нуля;
     * иначе — {@link IllegalArgumentException}. Журнал: {@code manual-read VC-200 0 1024}.
     */
    public byte[] read(String sku, long offset, int length) {
        log.add("manual-read " + sku + " " + offset + " " + length);
        byte[] f = file(sku);
        if (offset < 0 || length <= 0 || offset + length > f.length) {
            throw new IllegalArgumentException("кусок " + offset + "+" + length + " вне файла длиной " + f.length);
        }
        bytesRead.addAndGet(length);
        return Arrays.copyOfRange(f, (int) offset, (int) offset + length);
    }

    /** Весь файл целиком. Журнал: {@code manual-all VC-200}. */
    public byte[] all(String sku) {
        log.add("manual-all " + sku);
        byte[] f = file(sku);
        bytesRead.addAndGet(f.length);
        return f.clone();
    }

    private byte[] file(String sku) {
        byte[] f = sku == null ? null : files.get(sku);
        if (f == null) throw new NotFound(NotFound.Kind.MANUAL, sku);
        return f;
    }
}
