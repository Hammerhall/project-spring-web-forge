package io.hammerhall.springweb.core.air;

/** Нет аэропорта с таким кодом ИАТА. */
public final class AirportNotFound extends AirRefusal {
    private final String code;

    public AirportNotFound(String code) { super("аэропорт не найден: " + code); this.code = code; }

    public String code() { return code; }
}
