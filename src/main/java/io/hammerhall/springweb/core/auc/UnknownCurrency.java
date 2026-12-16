package io.hammerhall.springweb.core.auc;

/** Курса такой валюты у дома нет. */
public final class UnknownCurrency extends AuctionRefusal {
    private final String currency;
    public UnknownCurrency(String currency) { super("неизвестная валюта: " + currency); this.currency = currency; }
    public String currency() { return currency; }
}
