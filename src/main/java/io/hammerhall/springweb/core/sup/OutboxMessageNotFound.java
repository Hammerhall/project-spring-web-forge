package io.hammerhall.springweb.core.sup;

/** В исходящих нет сообщения с таким номером. */
public final class OutboxMessageNotFound extends SupportRefusal {
    private final long message;

    public OutboxMessageNotFound(long message) {
        super("в исходящих нет сообщения: " + message);
        this.message = message;
    }

    public long message() { return message; }
}
