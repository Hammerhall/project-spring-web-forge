package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Вопросы покупателей о товарах. Выборка — как запрос к базе: {@link #select} с условием, порядком и пределом,
 * или {@link #page} со смещением.
 */
public final class Questions {

    /** Вопрос: номер (у нового больше), товар, текст, сколько раз отмечен полезным, когда задан. */
    public record Question(long id, String sku, String text, int helpful, Instant askedAt) {}

    /** Порядок для {@link #page}: сначала полезные; сначала новые. */
    public enum Sort { HELPFUL, NEWEST }

    private final Map<Long, Question> questions = new TreeMap<>();
    private final CallLog log;

    public Questions(CallLog log) { this.log = log; }

    /** Для проверки: положить вопрос как есть. */
    public synchronized Questions put(Question q) { questions.put(q.id(), q); return this; }

    /**
     * До {@code limit} вопросов о товаре в порядке {@code sort}, пропустив {@code offset} первых; при равных — по возрастанию
     * номера. Журнал: {@code questions-page PH-15 HELPFUL 20 10}.
     */
    public synchronized List<Question> page(String sku, Sort sort, int offset, int limit) {
        log.add("questions-page " + sku + " " + sort + " " + offset + " " + limit);
        Comparator<Question> order = sort == Sort.HELPFUL
                ? Comparator.comparingInt(Question::helpful).reversed() : Comparator.comparing(Question::askedAt).reversed();
        return questions.values().stream().filter(q -> q.sku().equals(sku)).sorted(order).skip(offset).limit(limit).toList();
    }

    /**
     * Как запрос к базе: вопросы о товаре, которые проходят {@code where}, в порядке {@code orderBy}, не больше
     * {@code limit}. При равных по {@code orderBy} — по возрастанию номера. Журнал: {@code questions-select PH-15 10}.
     */
    public synchronized List<Question> select(String sku, Predicate<Question> where, Comparator<Question> orderBy, int limit) {
        log.add("questions-select " + sku + " " + limit);
        return questions.values().stream().filter(q -> q.sku().equals(sku)).filter(where).sorted(orderBy).limit(limit).toList();
    }

    /** Сколько вопросов о товаре. Журнал: {@code questions-count PH-15}. */
    public synchronized int count(String sku) {
        log.add("questions-count " + sku);
        return (int) questions.values().stream().filter(q -> q.sku().equals(sku)).count();
    }
}
