package io.hammerhall.springweb.core.sup;

import java.time.Instant;

/**
 * Событие журнала заявок.
 * <ul>
 *   <li>{@code seq} — номер события, сквозной по всем заявкам, растёт;</li>
 *   <li>{@code ticket}, {@code kind}, {@code at}, {@code actor} — с какой заявкой, что, когда и кто сделал (строкой,
 *       как передали ядру: оператор, клиент, бренд, автоправило);</li>
 *   <li>{@code version}, {@code status}, {@code queue} — версия, статус и очередь заявки сразу после события
 *       (у стёртой — {@code 0}, {@code null}, {@code null});</li>
 *   <li>{@code previousQueue} — для {@code MOVED}: откуда ушла;</li>
 *   <li>{@code message} — для {@code MESSAGE}, {@code NOTE} и {@code OPENED} с первым сообщением: номер сообщения;</li>
 *   <li>{@code otherTicket} — для {@code MERGED_INTO}: основная заявка; для {@code ABSORBED}: слитый дубль.</li>
 * </ul>
 */
public record TicketEvent(long seq, long ticket, EventKind kind, Instant at, String actor, long version,
                          TicketStatus status, String queue, String previousQueue, Long message, Long otherTicket) {}
