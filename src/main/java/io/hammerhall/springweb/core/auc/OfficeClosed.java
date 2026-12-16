package io.hammerhall.springweb.core.auc;

public final class OfficeClosed extends AuctionRefusal {
    private final String office;
    public OfficeClosed(String office) { super("приёмная закрыта: " + office); this.office = office; }
    public String office() { return office; }
}
