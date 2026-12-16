package io.hammerhall.springweb.core.sup;

/** Отказ ядра поддержки: правило службы не дало сделать действие. Какой это HTTP-статус — решает API. */
public abstract class SupportRefusal extends RuntimeException {
    protected SupportRefusal(String message) { super(message, null, false, false); }
}
