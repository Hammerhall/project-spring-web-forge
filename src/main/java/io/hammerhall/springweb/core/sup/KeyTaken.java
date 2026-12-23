package io.hammerhall.springweb.core.sup;

/** С этим ключом уже приходил другой запрос. */
public final class KeyTaken extends SupportRefusal {
    private final String key;

    public KeyTaken(String key) { super("ключ уже занят другим запросом: " + key); this.key = key; }

    public String key() { return key; }
}
