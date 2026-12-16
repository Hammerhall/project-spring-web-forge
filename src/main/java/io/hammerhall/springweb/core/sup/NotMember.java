package io.hammerhall.springweb.core.sup;

/** Оператора нет в этой очереди. */
public final class NotMember extends SupportRefusal {
    private final String queue;
    private final long operator;

    public NotMember(String queue, long operator) {
        super("оператора " + operator + " нет в очереди " + queue);
        this.queue = queue; this.operator = operator;
    }

    public String queue() { return queue; }
    public long operator() { return operator; }
}
