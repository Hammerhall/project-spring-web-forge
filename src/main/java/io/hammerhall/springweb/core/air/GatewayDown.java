package io.hammerhall.springweb.core.air;

/** Касса сломана: платёж не принят. */
public final class GatewayDown extends IllegalStateException {
    public GatewayDown(String pnr) { super("касса не приняла платёж по брони " + pnr); }
}
