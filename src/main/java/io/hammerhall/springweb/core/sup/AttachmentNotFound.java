package io.hammerhall.springweb.core.sup;

/** У заявки нет вложения с таким именем. */
public final class AttachmentNotFound extends SupportRefusal {
    private final long ticket;
    private final String name;

    public AttachmentNotFound(long ticket, String name) {
        super("у заявки " + ticket + " нет вложения " + name);
        this.ticket = ticket; this.name = name;
    }

    public long ticket() { return ticket; }
    public String name() { return name; }
}
