package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Банки, с которыми служба поддержки решает вопросы о возвратах: адрес банка и ключ, который банк выдал службе. Ключи у
 * банков разные.
 */
public final class BankKeys {

    /**
     * Банк.
     *
     * @param code код банка в адресах службы
     * @param url  адрес API банка, без черты на конце
     * @param key  ключ службы в этом банке
     */
    public record Bank(String code, String url, String key) {}

    private final Map<String, Bank> banks = new ConcurrentHashMap<>();
    private final CallLog log;

    public BankKeys(CallLog log) { this.log = log; }

    /** Для проверки: положить банк. */
    public BankKeys put(Bank bank) {
        banks.put(bank.code(), bank);
        return this;
    }

    /** Банк по коду; нет такого — {@link BankNotFound}. В журнал — {@code "bank КОД"}. */
    public Bank bank(String code) {
        log.add("bank " + code);
        Bank bank = banks.get(code);
        if (bank == null) {
            throw new BankNotFound(code);
        }
        return bank;
    }
}
