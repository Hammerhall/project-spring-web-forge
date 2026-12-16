package io.hammerhall.springweb.core.auc;

/** Специалиста с таким номером нет. */
public final class SpecialistNotFound extends AuctionRefusal {
    private final long specialist;
    public SpecialistNotFound(long specialist) { super("специалист не найден: " + specialist); this.specialist = specialist; }
    public long specialist() { return specialist; }
}
