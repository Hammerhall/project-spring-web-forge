package io.hammerhall.springweb.core.auc;

/** Карточки на этом языке у дома нет. */
public final class UnknownLanguage extends AuctionRefusal {
    private final String language;
    public UnknownLanguage(String language) { super("нет карточки на языке: " + language); this.language = language; }
    public String language() { return language; }
}
