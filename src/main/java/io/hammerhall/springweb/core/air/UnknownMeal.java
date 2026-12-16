package io.hammerhall.springweb.core.air;

/** Блюда с таким кодом нет в меню рейса. */
public final class UnknownMeal extends AirRefusal {
    private final String code;

    public UnknownMeal(String code) { super("блюда нет в меню рейса: " + code); this.code = code; }

    public String code() { return code; }
}
