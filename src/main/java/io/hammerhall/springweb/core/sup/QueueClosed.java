package io.hammerhall.springweb.core.sup;

/** Очередь закрыта: в неё не добавляют операторов. */
public final class QueueClosed extends SupportRefusal {
    private final String queue;

    public QueueClosed(String queue) {
        super("очередь закрыта: " + queue);
        this.queue = queue;
    }

    public String queue() { return queue; }
}
