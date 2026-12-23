package io.hammerhall.springweb.core.sto;

/**
 * Источник названия магазина — латиницей, как его пишут в сетевых заголовках ({@code Kremen Arbat}). У магазина он может
 * быть свой; название бывает разным от вопроса к вопросу: магазин переезжает и переименовывается на ходу.
 */
@FunctionalInterface
public interface ShopName {

    /** Название магазина сейчас. */
    String name();
}
