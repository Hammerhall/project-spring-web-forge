package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Курсы валют дома: сколько рублей за единицу валюты. Коды — как в ISO 4217, заглавными ({@code CHF}); рубль
 * ({@code RUB}) есть всегда, его курс — 1.
 */
public final class ExchangeRates {

    private final Map<String, BigDecimal> rates = new ConcurrentHashMap<>(Map.of("RUB", BigDecimal.ONE));
    private final CallLog log;

    public ExchangeRates(CallLog log) { this.log = log; }

    /** Для проверки: курс — сколько рублей за единицу валюты. */
    public ExchangeRates put(String currency, BigDecimal rublesPerUnit) { rates.put(currency, rublesPerUnit); return this; }

    /** Валюты дома по алфавиту. */
    public List<String> currencies() {
        log.add("currencies");
        return rates.keySet().stream().sorted().toList();
    }

    /** Рублей за единицу валюты. Нет такой — {@link UnknownCurrency}. */
    public BigDecimal rate(String currency) {
        log.add("rate " + currency);
        return find(currency);
    }

    /** Сумма в рублях — в валюте, два знака, округление к ближайшему (половина — к чётному). */
    public BigDecimal convert(Money rubles, String currency) {
        log.add("convert " + rubles + " " + currency);
        return BigDecimal.valueOf(rubles.kopecks(), 2).divide(find(currency), 2, RoundingMode.HALF_EVEN);
    }

    private BigDecimal find(String currency) {
        BigDecimal r = currency == null ? null : rates.get(currency);
        if (r == null) throw new UnknownCurrency(currency);
        return r;
    }
}
