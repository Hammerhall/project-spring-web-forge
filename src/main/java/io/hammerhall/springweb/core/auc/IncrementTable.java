package io.hammerhall.springweb.core.auc;

import java.util.List;

/**
 * Таблица шагов дома — только данные: от какой цены какой шаг. Ступени — по возрастанию {@code from}.
 * Первая ступень начинается с нуля.
 */
public record IncrementTable(List<Band> bands) {

    public record Band(Money from, Money step) {}

    /** Таблица дома: до 10 000 — 500, до 50 000 — 1 000, до 100 000 — 2 500, до 500 000 — 5 000, дальше — 25 000. */
    public static IncrementTable house() {
        return new IncrementTable(List.of(
                new Band(Money.rubles(0), Money.rubles(500)),
                new Band(Money.rubles(10_000), Money.rubles(1_000)),
                new Band(Money.rubles(50_000), Money.rubles(2_500)),
                new Band(Money.rubles(100_000), Money.rubles(5_000)),
                new Band(Money.rubles(500_000), Money.rubles(25_000))));
    }
}
