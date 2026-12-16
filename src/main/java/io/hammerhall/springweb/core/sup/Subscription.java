package io.hammerhall.springweb.core.sup;

/** Подписка на события ядра. {@link #close()} — отписаться; повторное закрытие ничего не делает. */
public interface Subscription extends AutoCloseable {

    /** Пустая подписка: закрывать нечего. */
    Subscription NONE = () -> {};

    @Override void close();
}
