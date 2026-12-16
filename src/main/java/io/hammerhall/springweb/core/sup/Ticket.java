package io.hammerhall.springweb.core.sup;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Заявка как её хранит ядро.
 * <ul>
 *   <li>{@code number} — номер заявки; {@code brand}, {@code queue}, {@code channel} — бренд, очередь, канал обращения;</li>
 *   <li>{@code requester} — кто обратился (личные данные); {@code subject} — тема;</li>
 *   <li>{@code status}, {@code priority}, {@code assignee} — статус, приоритет, номер оператора-исполнителя или {@code null};</li>
 *   <li>{@code tags}, {@code watchers} — теги и наблюдатели (логины), по порядку добавления; {@code fields} — поля
 *       бренда (номер заказа, модель устройства, …), по порядку добавления;</li>
 *   <li>{@code createdAt}, {@code updatedAt} — когда заведена и когда менялась последний раз (по часам ядра);</li>
 *   <li>{@code firstResponseDue} — срок первого ответа, который записали при приёме по правилу проверки
 *       ({@link Tickets.DueRule}); правила нет — {@code null};</li>
 *   <li>{@code mergedInto} — номер основной заявки, если эту слили как дубль, иначе {@code null};</li>
 *   <li>{@code version} — растёт на единицу с каждым изменением заявки: статус, карточка, сообщение, слияние, стирание.</li>
 * </ul>
 */
public record Ticket(long number, String brand, String queue, Channel channel, Requester requester, String subject,
                     TicketStatus status, Priority priority, Long assignee, List<String> tags, List<String> watchers,
                     Map<String, String> fields, Instant createdAt, Instant updatedAt, Instant firstResponseDue,
                     Long mergedInto, long version) {

    public Ticket {
        tags = tags == null ? List.of() : List.copyOf(tags);
        watchers = watchers == null ? List.of() : List.copyOf(watchers);
        fields = fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    /**
     * Для проверки: заявка с умолчаниями — канал {@code WEB}, у обратившегося только номер клиента, без исполнителя,
     * тегов, наблюдателей и полей, менялась в момент создания, без срока, не слита, версия 1.
     */
    public static Ticket of(long number, String brand, String queue, String customer, String subject,
                            TicketStatus status, Priority priority, Instant createdAt) {
        return new Ticket(number, brand, queue, Channel.WEB, Requester.of(customer), subject, status, priority, null,
                List.of(), List.of(), Map.of(), createdAt, createdAt, null, null, 1);
    }
}
