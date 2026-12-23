package io.hammerhall.springweb.core.sup;

/** Первый запрос с этим ключом ещё выполняется. */
public final class KeyBusy extends SupportRefusal {
    private final String key;

    public KeyBusy(String key) { super("запрос с этим ключом ещё выполняется: " + key); this.key = key; }

    public String key() { return key; }
}
