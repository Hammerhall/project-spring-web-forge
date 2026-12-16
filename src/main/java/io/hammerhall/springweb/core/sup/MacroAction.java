package io.hammerhall.springweb.core.sup;

/**
 * Действие макроса. Ядро действия не проверяет: какое пришло, такое и выполнит.
 * <ul>
 *   <li>{@link Reply} — публичный ответ клиенту в переписке ({@link MessageKind#CHAT});</li>
 *   <li>{@link SetStatus} — сменить статус;</li>
 *   <li>{@link AddTag} — добавить тег, если его ещё нет;</li>
 *   <li>{@link MoveToQueue} — перевести в очередь.</li>
 * </ul>
 */
public sealed interface MacroAction {

    record Reply(String text) implements MacroAction {}

    record SetStatus(TicketStatus status) implements MacroAction {}

    record AddTag(String tag) implements MacroAction {}

    record MoveToQueue(String queue) implements MacroAction {}
}
