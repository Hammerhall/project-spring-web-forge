package io.hammerhall.springweb.core.auc;

public final class UnknownDepartment extends AuctionRefusal {
    private final String department;
    public UnknownDepartment(String department) { super("нет отдела: " + department); this.department = department; }
    public String department() { return department; }
}
