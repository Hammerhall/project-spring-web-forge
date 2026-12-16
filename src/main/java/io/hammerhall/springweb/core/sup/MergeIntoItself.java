package io.hammerhall.springweb.core.sup;

/** Заявку сливают саму в себя. */
public final class MergeIntoItself extends SupportRefusal {
    private final long ticket;

    public MergeIntoItself(long ticket) {
        super("слияние заявки с собой: " + ticket);
        this.ticket = ticket;
    }

    public long ticket() { return ticket; }
}
