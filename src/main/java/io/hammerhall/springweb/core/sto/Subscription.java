package io.hammerhall.springweb.core.sto;

/** Подписка на события ядра. Пока её не сняли, ядро держит слушателя и шлёт ему события. */
public interface Subscription extends AutoCloseable {

    /** Снять подписку. Повторное снятие ничего не делает. */
    void cancel();

    /** То же, что {@link #cancel()}. */
    @Override default void close() { cancel(); }
}
