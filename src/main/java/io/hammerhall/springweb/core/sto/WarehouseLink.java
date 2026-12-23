package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;

/** Связь магазина со складом: спросить склад, на связи ли он. Как склад ответит, решает проверка. */
public final class WarehouseLink {

    /**
     * Ответ склада: на связи ли он, сколько заданий на сборку ждёт в очереди и за сколько миллисекунд пришёл ответ.
     */
    public record Reply(boolean online, int queue, long replyMs) {}

    private final CallLog log;
    private volatile Reply reply = new Reply(true, 0, 1);

    public WarehouseLink(CallLog log) { this.log = log; }

    /** Для проверки: как склад отвечает с этой минуты. */
    public WarehouseLink answers(Reply reply) { this.reply = reply; return this; }

    /** Спросить склад. Не на связи — тоже ответ, а не исключение. Журнал: {@code warehouse-ask}. */
    public Reply ask() {
        log.add("warehouse-ask");
        return reply;
    }
}
