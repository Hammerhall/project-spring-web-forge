package io.hammerhall.springweb.core.air;

/** Билет уже обменян; {@code newNumber} — билет, который выписан взамен. */
public final class TicketExchanged extends AirRefusal {
    private final String number;
    private final String newNumber;

    public TicketExchanged(String number, String newNumber) { super("билет " + number + " уже обменян на " + newNumber); this.number = number; this.newNumber = newNumber; }

    public String number() { return number; }
    public String newNumber() { return newNumber; }
}
