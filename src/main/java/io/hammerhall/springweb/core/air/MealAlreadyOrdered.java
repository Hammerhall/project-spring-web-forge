package io.hammerhall.springweb.core.air;

/** Питание пассажиру уже заказано: менять — другим вызовом. */
public final class MealAlreadyOrdered extends AirRefusal {
    private final String pnr;
    private final int passenger;

    public MealAlreadyOrdered(String pnr, int passenger) { super("у пассажира " + passenger + " брони " + pnr + " питание уже заказано"); this.pnr = pnr; this.passenger = passenger; }

    public String pnr() { return pnr; }
    public int passenger() { return passenger; }
}
