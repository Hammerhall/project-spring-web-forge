package io.hammerhall.springweb.core.air;

/**
 * Отказ ядра авиакомпании: правило мира не дало сделать действие (рейса нет, билет уже обменян, мест не осталось).
 * Какой это ответ клиенту — решает тот, кто вызывал ядро. Сбой ядра — не отказ: это {@link IllegalStateException}.
 */
public abstract class AirRefusal extends RuntimeException {
    protected AirRefusal(String message) { super(message, null, false, false); }
}
