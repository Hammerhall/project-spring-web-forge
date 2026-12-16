package io.hammerhall.springweb.core.air;

import java.math.BigDecimal;
import java.util.List;

/**
 * Цена брони: валюта, тариф, таксы и сборы, итог и тарифный код ({@code "YFLX"}). Суммы — {@link BigDecimal} в
 * единицах валюты, с копейками.
 */
public record Fare(String currency, BigDecimal base, List<Tax> taxes, BigDecimal total, String basis) {

    /** Такса или сбор: код ({@code "YQ"}, {@code "RI"}) и сумма. */
    public record Tax(String code, BigDecimal amount) {}

    /** Цена с итогом: тариф плюс все таксы. */
    public static Fare of(String currency, String basis, BigDecimal base, Tax... taxes) {
        BigDecimal total = base;
        for (Tax tax : taxes) total = total.add(tax.amount());
        return new Fare(currency, base, List.of(taxes), total, basis);
    }
}
