package io.hammerhall.springweb.core.sup;

/**
 * Хранилище записей о запросах с ключом повтора: одна запись на ключ. О времени и о том, что значит запись, хранилище не
 * знает. Оно может быть общим на несколько копий приложения: оба действия атомарны и между копиями.
 */
public interface ReplyStore {

    /** Запись по ключу; нет — {@code null}. */
    KeptReply find(String key);

    /**
     * Заменить запись: сделать {@code next}, только если сейчас по ключу лежит именно {@code seen}. {@code seen} —
     * {@code null}: записи быть не должно. {@code next} — {@code null}: запись убрать. Лежит другое — ничего не
     * меняется, ответ {@code false}.
     */
    boolean swap(String key, KeptReply seen, KeptReply next);
}
