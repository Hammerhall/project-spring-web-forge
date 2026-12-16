package io.hammerhall.springweb.core.sto;

/**
 * Отказ ядра магазина: правило «Кременя» не дало сделать действие. Отказ — с понятным именем и полями;
 * HTTP-статуса у него нет — какой статус ответить, решает задача.
 */
public abstract class ShopRefusal extends RuntimeException {
    protected ShopRefusal(String message) { super(message, null, false, false); }
}
