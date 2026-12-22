package io.hammerhall.springweb.core.sto;

/** Книга денег занята и запись не взяла: в ней ничего не изменилось. */
public final class MoneyBookBusy extends ShopRefusal {
    private final String payment;

    public MoneyBookBusy(String payment) {
        super("книга денег занята, запись по платежу " + payment + " не сделана");
        this.payment = payment;
    }

    public String payment() { return payment; }
}
