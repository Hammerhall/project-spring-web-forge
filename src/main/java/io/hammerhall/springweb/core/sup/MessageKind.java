package io.hammerhall.springweb.core.sup;

/**
 * Вид сообщения в заявке: {@code CUSTOMER} — пишет клиент; {@code CHAT} — ответ оператора в переписке (чат, портал);
 * {@code EMAIL} — ответ оператора письмом: письмо встаёт в исходящие; {@code NOTE} — внутренняя заметка, клиент её
 * не видит.
 */
public enum MessageKind { CUSTOMER, CHAT, EMAIL, NOTE }
