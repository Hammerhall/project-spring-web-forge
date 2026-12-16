package io.hammerhall.springweb.core.sup;

/** Такой очереди нет. */
public final class QueueNotFound extends SupportRefusal {
    private final String queue;

    public QueueNotFound(String queue) {
        super("очередь не найдена: " + queue);
        this.queue = queue;
    }

    public String queue() { return queue; }
}
