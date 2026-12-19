package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Тексты ответов API поддержки на языках клиентов: у каждого языка (тег: {@code ru}, {@code en}, {@code kk}) —
 * тексты по ключам, как {@code preferences.invalid}. Тексты пишут редакторы службы; ядро их только хранит: какой язык
 * выбрать, какой текст взять и что подставить вместо {@code {0}} — решает API.
 */
public final class ProblemTexts {

    private final Map<String, Map<String, String>> byLanguage = new ConcurrentHashMap<>();
    private final CallLog log;

    public ProblemTexts(CallLog log) { this.log = log; }

    /** Для проверки: текст {@code key} на языке {@code language}. */
    public ProblemTexts put(String language, String key, String text) {
        synchronized (byLanguage) {
            byLanguage.computeIfAbsent(language, l -> new LinkedHashMap<>()).put(key, text);
        }
        return this;
    }

    /** Все тексты языка: ключ → текст, в порядке добавления; текстов на этом языке нет — пусто. */
    public Map<String, String> texts(String language) {
        log.add("texts " + language);
        synchronized (byLanguage) {
            Map<String, String> texts = byLanguage.get(language);
            return texts == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(texts));
        }
    }
}
