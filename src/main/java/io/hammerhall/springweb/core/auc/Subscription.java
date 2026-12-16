package io.hammerhall.springweb.core.auc;

/** Подписка на события ядра. {@link #close()} снимает её; повторное закрытие ничего не делает. */
@FunctionalInterface
public interface Subscription extends AutoCloseable {

    /** Подписка, которой нечего снимать. */
    Subscription NONE = () -> {};

    @Override void close();
}
