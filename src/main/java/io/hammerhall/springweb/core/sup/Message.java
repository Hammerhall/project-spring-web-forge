package io.hammerhall.springweb.core.sup;

import java.time.Instant;

/**
 * Сообщение в заявке: номер (сквозной по всем заявкам), заявка, вид, автор (номер клиента или оператора — строкой,
 * как передали), текст, время. {@code outbox} — номер письма в исходящих для ответа письмом, иначе {@code null}.
 * После стирания личных данных текста нет ({@code null}).
 */
public record Message(long id, long ticket, MessageKind kind, String author, String text, Instant at, Long outbox) {}
