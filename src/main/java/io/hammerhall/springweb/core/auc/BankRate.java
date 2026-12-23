package io.hammerhall.springweb.core.auc;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ответ банка на вопрос о курсе.
 *
 * @param currency валюта, код ISO 4217: {@code CHF}
 * @param day      день, на который действует курс
 * @param rate     рублей за единицу валюты
 */
public record BankRate(String currency, LocalDate day, BigDecimal rate) {}
