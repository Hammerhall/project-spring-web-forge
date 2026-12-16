package io.hammerhall.springweb.core.air;

/** Нет борта с таким регистрационным номером. */
public final class AircraftNotFound extends AirRefusal {
    private final String registration;

    public AircraftNotFound(String registration) { super("борт не найден: " + registration); this.registration = registration; }

    public String registration() { return registration; }
}
