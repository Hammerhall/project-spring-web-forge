package io.hammerhall.springweb.core.auc;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Рубли в копейках. Строка — «125000.00»: точка, два знака, без пробелов. */
public record Money(long kopecks) implements Comparable<Money> {

    public static Money rubles(long rubles) { return new Money(Math.multiplyExact(rubles, 100)); }

    /** Разбор «125000.00» или «125000». Неверная строка — {@link IllegalArgumentException}. */
    public static Money parse(String text) {
        if (text == null || !text.matches("\\d{1,13}(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException("не сумма: " + text);
        }
        return new Money(new BigDecimal(text).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact());
    }

    public Money plus(Money other) { return new Money(Math.addExact(kopecks, other.kopecks)); }
    public Money minus(Money other) { return new Money(Math.subtractExact(kopecks, other.kopecks)); }
    public boolean isLessThan(Money other) { return kopecks < other.kopecks; }

    @Override public int compareTo(Money o) { return Long.compare(kopecks, o.kopecks); }

    /** «125000.00». */
    @Override public String toString() { return BigDecimal.valueOf(kopecks, 2).toPlainString(); }
}
