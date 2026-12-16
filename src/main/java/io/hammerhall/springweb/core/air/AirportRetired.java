package io.hammerhall.springweb.core.air;

/** Аэропорт закрыт навсегда; {@code successor} — код аэропорта, куда ушли его рейсы. */
public final class AirportRetired extends AirRefusal {
    private final String code;
    private final String successor;

    public AirportRetired(String code, String successor) { super("аэропорт " + code + " закрыт, его рейсы ушли в " + successor); this.code = code; this.successor = successor; }

    public String code() { return code; }
    public String successor() { return successor; }
}
