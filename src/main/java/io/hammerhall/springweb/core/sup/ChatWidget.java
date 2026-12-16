package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Окно чата на сайте бренда: на связи ли операторы и сколько людей ждёт. */
public final class ChatWidget {

    /** Состояние очереди чата бренда: на связи ли, сколько ждут, примерное ожидание в минутах. */
    public record WidgetState(String brand, boolean online, int waiting, int expectedWaitMinutes) {}

    private final Map<String, WidgetState> states = new ConcurrentHashMap<>();
    private final CallLog log;

    public ChatWidget(CallLog log) { this.log = log; }

    /** Для проверки: состояние чата бренда. */
    public ChatWidget put(WidgetState state) { states.put(state.brand(), state); return this; }

    /** Состояние чата бренда; нет такого бренда — {@link BrandNotFound}. */
    public WidgetState state(String brand) {
        log.add("widget " + brand);
        WidgetState state = brand == null ? null : states.get(brand);
        if (state == null) throw new BrandNotFound(brand);
        return state;
    }
}
