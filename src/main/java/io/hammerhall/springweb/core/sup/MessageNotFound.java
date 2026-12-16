package io.hammerhall.springweb.core.sup;

/** Сообщения с таким номером нет. */
public final class MessageNotFound extends SupportRefusal {
    private final long message;

    public MessageNotFound(long message) {
        super("сообщение не найдено: " + message);
        this.message = message;
    }

    public long message() { return message; }
}
