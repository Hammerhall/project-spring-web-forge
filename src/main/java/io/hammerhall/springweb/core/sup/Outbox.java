package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;

/**
 * Исходящие письма и СМС клиентам. Служба рассылки забирает их и присылает квитанции. Хранилище общее с заявками
 * (создаёт {@link TicketDesk}); ответ оператора письмом встаёт сюда сам.
 */
public final class Outbox {

    /** Канал отправки. */
    public enum OutboxChannel { EMAIL, SMS }

    /** Статус отправки: поставлено в очередь рассылки, отправлено, доставлено, не доставлено. */
    public enum DeliveryStatus { QUEUED, SENT, DELIVERED, FAILED }

    /** Запись истории отправки: когда, какой статус, причина (код причины — строкой как есть, может быть {@code null}). */
    public record DeliveryEvent(Instant at, DeliveryStatus status, String reason) {}

    /**
     * Сообщение в исходящих: номер, заявка, канал, адрес (почта или телефон), текст, текущий статус, когда поставлено,
     * когда получило текущий статус. После стирания личных данных адреса и текста нет.
     */
    public record OutboxMessage(long id, long ticket, OutboxChannel channel, String to, String text, DeliveryStatus status,
                                Instant createdAt, Instant statusAt) {}

    private final CallLog log;
    private final TicketStore store;

    Outbox(CallLog log, TicketStore store) { this.log = log; this.store = store; }

    /** Для проверки: положить сообщение как есть (история — одна запись с его статусом). */
    public Outbox put(OutboxMessage message) { store.putLetter(message); return this; }

    /** Для проверки: следующие {@code times} отправок письмом падают {@link MailGatewayDown}. */
    public Outbox failNext(int times) { store.failMail(times); return this; }

    /**
     * Поставить в исходящие письмо или СМС по заявке: статус {@code QUEUED}. Нет заявки — {@link TicketNotFound},
     * стёрта — {@link TicketErased}; сбой почтового шлюза — {@link MailGatewayDown}.
     */
    public OutboxMessage enqueue(long ticket, OutboxChannel channel, String to, String text) {
        log.add("enqueue " + ticket + " " + channel);
        return store.enqueue(ticket, channel, to, text);
    }

    /** Сообщение по номеру; нет такого — {@link OutboxMessageNotFound}. */
    public OutboxMessage message(long id) {
        log.add("outbox " + id);
        return store.letter(id);
    }

    /** Исходящие по заявке, по номеру. */
    public List<OutboxMessage> ofTicket(long ticket) {
        log.add("outbox-ticket " + ticket);
        return store.letters(ticket);
    }

    /** История отправки по порядку записи. */
    public List<DeliveryEvent> history(long id) {
        log.add("outbox-history " + id);
        return store.deliveries(id);
    }

    /** Поставить текущий статус (как велели, без сверки) и дописать его в историю. */
    public OutboxMessage setStatus(long id, DeliveryStatus status, Instant at, String reason) {
        log.add("outbox-status " + id + " " + status);
        return store.setDelivery(id, status, at, reason);
    }

    /** Только дописать в историю — текущий статус не меняется. */
    public void appendHistory(long id, DeliveryStatus status, Instant at, String reason) {
        log.add("outbox-note " + id + " " + status);
        store.noteDelivery(id, status, at, reason);
    }
}
