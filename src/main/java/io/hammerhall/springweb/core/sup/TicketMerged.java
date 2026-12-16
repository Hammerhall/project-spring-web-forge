package io.hammerhall.springweb.core.sup;

/** Заявку слили как дубль: менять её нельзя, она живёт в основной {@code into}. */
public final class TicketMerged extends SupportRefusal {
    private final long ticket;
    private final long into;

    public TicketMerged(long ticket, long into) {
        super("заявка " + ticket + " слита в " + into);
        this.ticket = ticket; this.into = into;
    }

    public long ticket() { return ticket; }
    public long into() { return into; }
}
