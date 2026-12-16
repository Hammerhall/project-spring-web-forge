package io.hammerhall.springweb.core.air;

import java.time.Instant;

/** Заказ питания на рейс закрыт: срок {@code deadline} прошёл. */
public final class MealOrderClosed extends AirRefusal {
    private final Instant deadline;

    public MealOrderClosed(Instant deadline) { super("заказ питания закрыт с " + deadline); this.deadline = deadline; }

    public Instant deadline() { return deadline; }
}
