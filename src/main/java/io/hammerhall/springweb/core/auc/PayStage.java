package io.hammerhall.springweb.core.auc;

/**
 * Стадия счёта покупателя. Сотрудники дома видят её на экранах словами: {@link #toString()} — по-русски, имя константы —
 * латиницей.
 */
public enum PayStage {

    /** Счёт выставлен, оплачен не весь. */
    OPEN("Ждёт оплаты"),
    /** Счёт оплачен целиком. */
    PAID("Оплачен"),
    /** Счёт аннулирован. */
    CANCELLED("Аннулирован");

    private final String words;

    PayStage(String words) { this.words = words; }

    /** Стадия счёта из книги счетов. */
    public static PayStage of(InvoiceLedger.Invoice invoice) { return valueOf(invoice.status().name()); }

    /** «Оплачен». */
    @Override public String toString() { return words; }
}
