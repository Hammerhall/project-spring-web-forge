package io.hammerhall.springweb.core.air;

/** Нет путешественника с таким номером. */
public final class TravellerNotFound extends AirRefusal {
    private final long traveller;

    public TravellerNotFound(long traveller) { super("путешественник не найден: " + traveller); this.traveller = traveller; }

    public long traveller() { return traveller; }
}
