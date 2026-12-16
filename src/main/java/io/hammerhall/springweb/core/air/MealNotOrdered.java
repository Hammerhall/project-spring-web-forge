package io.hammerhall.springweb.core.air;

/** Пассажиру питание не заказано. */
public final class MealNotOrdered extends AirRefusal {
    private final String pnr;
    private final int passenger;

    public MealNotOrdered(String pnr, int passenger) { super("у пассажира " + passenger + " брони " + pnr + " питание не заказано"); this.pnr = pnr; this.passenger = passenger; }

    public String pnr() { return pnr; }
    public int passenger() { return passenger; }
}
