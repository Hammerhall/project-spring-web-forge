package io.hammerhall.springweb.core.auc;

/** Договора комиссии (партии комитента) с таким номером нет. */
public final class ContractNotFound extends AuctionRefusal {
    private final long contract;
    public ContractNotFound(long contract) { super("договор не найден: " + contract); this.contract = contract; }
    public long contract() { return contract; }
}
