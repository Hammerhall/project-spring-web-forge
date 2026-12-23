package io.hammerhall.springweb.core.air;

/** Служба экипажа не ответила: сбоит или её ожидание прервали. {@code service} — {@code schedule}, {@code weather}, {@code load}. */
public final class CrewServiceDown extends IllegalStateException {
    private final String service;

    public CrewServiceDown(String service, String why) {
        super("служба " + service + ": " + why);
        this.service = service;
    }

    public String service() { return service; }
}
