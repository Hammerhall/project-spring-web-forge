package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Прайс поставщика на день: всё, что он готов привезти.
 *
 * @param supplier поставщик
 * @param day      на какой день цены
 * @param lines    строки прайса, по одной на товар
 */
public record SupplierPrice(String supplier, LocalDate day, List<Line> lines) {

    public SupplierPrice { lines = List.copyOf(lines); }

    /**
     * Строка прайса.
     *
     * @param sku   артикул
     * @param title название, как его пишет поставщик
     * @param price закупочная цена
     */
    public record Line(String sku, String title, BigDecimal price) {}

    /** Сумма закупочных цен: по ней сверяют, что прайс дошёл целиком. */
    public BigDecimal sum() { return lines.stream().map(Line::price).reduce(BigDecimal.ZERO, BigDecimal::add); }
}
