package io.hammerhall.springweb.core.sup;

/** С таким банком служба не работает. */
public final class BankNotFound extends SupportRefusal {
    private final String bank;

    public BankNotFound(String bank) {
        super("банк не найден: " + bank);
        this.bank = bank;
    }

    public String bank() { return bank; }
}
