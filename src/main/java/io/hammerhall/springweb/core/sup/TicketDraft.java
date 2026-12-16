package io.hammerhall.springweb.core.sup;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Новая заявка: бренд (обязателен), очередь, канал, кто обратился, тема, первое сообщение клиента ({@code null} — без
 * сообщения), приоритет, теги, поля бренда. Пустые значения — умолчания: канал {@code WEB}, приоритет {@code NORMAL},
 * без тегов и полей.
 */
public record TicketDraft(String brand, String queue, Channel channel, Requester requester, String subject, String text,
                          Priority priority, List<String> tags, Map<String, String> fields) {

    public TicketDraft {
        if (brand == null) throw new IllegalArgumentException("у новой заявки нет бренда");
        channel = channel == null ? Channel.WEB : channel;
        requester = requester == null ? Requester.of(null) : requester;
        priority = priority == null ? Priority.NORMAL : priority;
        tags = tags == null ? List.of() : List.copyOf(tags);
        fields = fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    /** Заявка с сайта: бренд, очередь, номер клиента, тема; тема же — первое сообщение. */
    public static TicketDraft of(String brand, String queue, String customer, String subject) {
        return new TicketDraft(brand, queue, Channel.WEB, Requester.of(customer), subject, subject, null, null, null);
    }
}
