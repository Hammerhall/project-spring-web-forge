package io.hammerhall.springweb.core.auc;

/** Подписки на бумажный каталог нет: ключ — токен из письма или номер клиента. */
public final class SubscriptionNotFound extends AuctionRefusal {
    private final String key;
    public SubscriptionNotFound(String key) { super("подписка не найдена: " + key); this.key = key; }
    public String key() { return key; }
}
