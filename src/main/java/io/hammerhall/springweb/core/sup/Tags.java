package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Ярлыки, которые операторы ставят на заявки: {@code refund}, {@code delivery}, {@code vip}, … */
public final class Tags {
    private final List<String> tags = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public Tags(CallLog log) { this.log = log; }

    /** Для проверки: добавить ярлыки в конец списка. */
    public Tags put(String... names) { tags.addAll(List.of(names)); return this; }

    /** Все ярлыки в порядке добавления. */
    public List<String> all() {
        log.add("tags");
        return List.copyOf(tags);
    }
}
