package io.hammerhall.springweb.core.air;

import java.math.BigDecimal;

/** Вес меньше нуля. */
public final class NegativeWeight extends AirRefusal {
    private final BigDecimal kilos;

    public NegativeWeight(BigDecimal kilos) { super("вес меньше нуля: " + kilos); this.kilos = kilos; }

    public BigDecimal kilos() { return kilos; }
}
