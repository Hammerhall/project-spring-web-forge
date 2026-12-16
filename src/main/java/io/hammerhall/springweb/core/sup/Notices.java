package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Тексты уведомлений клиентам («заявка принята», «заявка решена») — у каждого бренда свой набор переводов.
 * Язык — тег языка ({@code ru}, {@code en}, {@code kk}, {@code pt-BR}). Подбирать язык ядро не умеет: отдаёт все
 * переводы как есть.
 */
public final class Notices {

    private final Map<String, Map<String, String>> texts = new ConcurrentHashMap<>();
    private final CallLog log;

    public Notices(CallLog log) { this.log = log; }

    /** Для проверки: перевод уведомления {@code kind} бренда на язык {@code language}. */
    public Notices put(String brand, String kind, String language, String text) {
        synchronized (texts) {
            texts.computeIfAbsent(key(brand, kind), k -> new LinkedHashMap<>()).put(language, text);
        }
        return this;
    }

    /**
     * Все переводы уведомления: тег языка → текст, в порядке добавления. Нет ни одного — {@link NoticeNotFound}.
     */
    public Map<String, String> translations(String brand, String kind) {
        log.add("notices " + brand + " " + kind);
        synchronized (texts) {
            Map<String, String> all = texts.get(key(brand, kind));
            if (all == null || all.isEmpty()) throw new NoticeNotFound(brand, kind);
            return Collections.unmodifiableMap(new LinkedHashMap<>(all));
        }
    }

    private static String key(String brand, String kind) { return brand + "\n" + kind; }
}
