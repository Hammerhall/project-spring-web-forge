package io.hammerhall.springweb.core.sup;

/** Такого оператора нет. */
public final class OperatorNotFound extends SupportRefusal {
    private final long operator;

    public OperatorNotFound(long operator) {
        super("оператор не найден: " + operator);
        this.operator = operator;
    }

    public long operator() { return operator; }
}
