package io.hammerhall.springweb.core.sup;

/**
 * Что случилось с заявкой — вид события журнала {@link TicketJournal}.
 * <ul>
 *   <li>{@code OPENED} — заявка заведена;</li>
 *   <li>{@code MESSAGE} — сообщение клиента или публичный ответ оператора; {@code NOTE} — внутренняя заметка;</li>
 *   <li>{@code STATUS} — смена статуса; {@code ASSIGNED} — смена исполнителя; {@code MOVED} — переход в другую
 *       очередь; {@code UPDATED} — правка карточки или свойств (приоритет, теги, наблюдатели, поля бренда);</li>
 *   <li>{@code MERGED_INTO} — эту заявку слили как дубль в основную; {@code ABSORBED} — в эту заявку слили дубль;</li>
 *   <li>{@code SCRUBBED} — из заявки стёрты личные данные; {@code ERASED} — заявка стёрта целиком.</li>
 * </ul>
 */
public enum EventKind { OPENED, MESSAGE, NOTE, STATUS, ASSIGNED, MOVED, UPDATED, MERGED_INTO, ABSORBED, SCRUBBED, ERASED }
