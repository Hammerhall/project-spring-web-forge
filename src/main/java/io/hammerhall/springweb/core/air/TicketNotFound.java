package io.hammerhall.springweb.core.air;

/** Нет билета с таким номером. */
public final class TicketNotFound extends AirRefusal {
    private final String number;

    public TicketNotFound(String number) { super("билет не найден: " + number); this.number = number; }

    public String number() { return number; }
}
