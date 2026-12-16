package io.hammerhall.springweb.core.air;

/** Подписка на перемены в ядре. {@link #close()} отписывает; повторный {@code close()} ничего не делает. */
@FunctionalInterface
public interface Subscription extends AutoCloseable {
    @Override
    void close();
}
