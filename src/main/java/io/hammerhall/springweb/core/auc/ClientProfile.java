package io.hammerhall.springweb.core.auc;

import java.time.LocalDate;
import java.util.Set;

/**
 * Анкета клиента дома. Сам клиент правит имя, телефон, почту, адрес доставки и подписки на отделы; остальное —
 * поля дома: лимит ставок, проверка личности, паддл, статус, сколько потратил и когда покупал последний раз,
 * а в адресе — отметка, что дом его проверил. {@code version} ведёт ядро.
 */
public record ClientProfile(long id, String name, String phone, String email, Address address,
                            Set<String> subscriptions, Money bidLimit, boolean identityVerified, Integer paddle,
                            String status, Money spent, LocalDate lastPurchase, long version) {

    /** Адрес доставки. {@code verified} — поле дома: адрес проверен курьерской службой. */
    public record Address(String city, String street, String postcode, boolean verified) {}

    /** Новый клиент без подписок, лимита и покупок; личность не проверена; версия 1. */
    public static ClientProfile of(long id, String name, String phone, String email, Address address) {
        return new ClientProfile(id, name, phone, email, address, Set.of(), null, false, null, "NEW", new Money(0),
                null, 1);
    }

    public ClientProfile withSubscriptions(Set<String> v) { return new ClientProfile(id, name, phone, email, address, Set.copyOf(v), bidLimit, identityVerified, paddle, status, spent, lastPurchase, version); }
    public ClientProfile withBidLimit(Money v) { return new ClientProfile(id, name, phone, email, address, subscriptions, v, identityVerified, paddle, status, spent, lastPurchase, version); }
    public ClientProfile withIdentityVerified(boolean v) { return new ClientProfile(id, name, phone, email, address, subscriptions, bidLimit, v, paddle, status, spent, lastPurchase, version); }
    public ClientProfile withPaddle(Integer v) { return new ClientProfile(id, name, phone, email, address, subscriptions, bidLimit, identityVerified, v, status, spent, lastPurchase, version); }
    public ClientProfile withStatus(String v) { return new ClientProfile(id, name, phone, email, address, subscriptions, bidLimit, identityVerified, paddle, v, spent, lastPurchase, version); }
    public ClientProfile withPurchases(Money spentTotal, LocalDate last) { return new ClientProfile(id, name, phone, email, address, subscriptions, bidLimit, identityVerified, paddle, status, spentTotal, last, version); }
    public ClientProfile withVersion(long v) { return new ClientProfile(id, name, phone, email, address, subscriptions, bidLimit, identityVerified, paddle, status, spent, lastPurchase, v); }
}
