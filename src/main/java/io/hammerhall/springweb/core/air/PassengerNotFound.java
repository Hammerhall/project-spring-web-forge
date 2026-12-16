package io.hammerhall.springweb.core.air;

/** В брони нет пассажира с таким номером (номера — с 1). */
public final class PassengerNotFound extends AirRefusal {
    private final String pnr;
    private final int passenger;

    public PassengerNotFound(String pnr, int passenger) { super("в брони " + pnr + " нет пассажира " + passenger); this.pnr = pnr; this.passenger = passenger; }

    public String pnr() { return pnr; }
    public int passenger() { return passenger; }
}
