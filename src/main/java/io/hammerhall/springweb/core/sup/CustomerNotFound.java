package io.hammerhall.springweb.core.sup;

/** Такого клиента нет. */
public final class CustomerNotFound extends SupportRefusal {
    private final String customer;

    public CustomerNotFound(String customer) {
        super("клиент не найден: " + customer);
        this.customer = customer;
    }

    public String customer() { return customer; }
}
