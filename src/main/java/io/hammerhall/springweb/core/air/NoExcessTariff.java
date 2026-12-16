package io.hammerhall.springweb.core.air;

/** На этом направлении нет тарифа на багаж сверх нормы. */
public final class NoExcessTariff extends AirRefusal {
    private final String from;
    private final String to;

    public NoExcessTariff(String from, String to) { super("нет тарифа на сверхнормативный багаж: " + from + "-" + to); this.from = from; this.to = to; }

    public String from() { return from; }
    public String to() { return to; }
}
