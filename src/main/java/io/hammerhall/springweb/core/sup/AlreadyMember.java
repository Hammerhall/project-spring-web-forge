package io.hammerhall.springweb.core.sup;

/** Оператор уже в этой очереди. */
public final class AlreadyMember extends SupportRefusal {
    private final String queue;
    private final long operator;

    public AlreadyMember(String queue, long operator) {
        super("оператор " + operator + " уже в очереди " + queue);
        this.queue = queue; this.operator = operator;
    }

    public String queue() { return queue; }
    public long operator() { return operator; }
}
