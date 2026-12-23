package io.hammerhall.springweb.core.air;

/** Касса молчит: ответа на платёж не дождались. */
public final class GatewayTimeout extends IllegalStateException {
    public GatewayTimeout(String pnr) { super("касса не ответила по брони " + pnr); }
}
