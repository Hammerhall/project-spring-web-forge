package io.hammerhall.springweb.core.air;

/**
 * Задержка внутри долгого вызова ядра: печать талонов, обмен билета, пересадка пассажира. Ядро проходит её перед
 * каждой долгой частью работы, а когда она пропустит — решает проверка. {@link #OPEN} — без задержки.
 */
@FunctionalInterface
public interface Gate {

    void pass();

    /** Без задержки. */
    Gate OPEN = () -> {};
}
