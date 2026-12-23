package io.hammerhall.springweb.core.sup;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Хранилище записей о запросах с ключом в памяти приложения. */
public final class MemoryReplyStore implements ReplyStore {

    private final Map<String, KeptReply> kept = new ConcurrentHashMap<>();

    @Override public KeptReply find(String key) { return kept.get(key); }

    @Override
    public boolean swap(String key, KeptReply seen, KeptReply next) {
        if (seen == null) {
            return next == null ? !kept.containsKey(key) : kept.putIfAbsent(key, next) == null;
        }
        return next == null ? kept.remove(key, seen) : kept.replace(key, seen, next);
    }
}
