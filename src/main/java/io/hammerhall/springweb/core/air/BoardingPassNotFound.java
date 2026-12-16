package io.hammerhall.springweb.core.air;

/** Нет такого посадочного талона. */
public final class BoardingPassNotFound extends AirRefusal {
    private final String pass;

    public BoardingPassNotFound(String pass) { super("посадочный талон не найден: " + pass); this.pass = pass; }

    public String pass() { return pass; }
}
