package io.hammerhall.springweb.core.auc;

/**
 * Задержка долгого вызова ядра: вызов стоит в {@link #pass()}, пока его не отпустит проверка. Так проверка
 * держит перевод, опись или выставление счетов «минуты» и успевает прислать повтор, отмену или второй запрос.
 */
@FunctionalInterface
public interface Gate {

    /** Без задержки. */
    Gate OPEN = () -> {};

    void pass();
}
