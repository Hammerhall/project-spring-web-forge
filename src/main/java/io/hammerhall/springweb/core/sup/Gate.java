package io.hammerhall.springweb.core.sup;

/**
 * Задержка долгого вызова ядра: проверка решает, когда вызов пройдёт дальше (или что он упадёт). Вызов ядра зовёт
 * {@link #pass()} до того, как что-то изменить.
 */
public interface Gate {

    void pass();

    /** Без задержки. */
    static Gate open() { return () -> {}; }
}
