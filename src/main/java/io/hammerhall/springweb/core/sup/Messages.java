package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.function.Consumer;

/**
 * Сообщения заявок: переписка с клиентом и внутренние заметки. Хранилище общее с заявками (создаёт
 * {@link TicketDesk}). Номера сообщений сквозные по всем заявкам и растут.
 */
public final class Messages {

    private final CallLog log;
    private final TicketStore store;

    Messages(CallLog log, TicketStore store) { this.log = log; this.store = store; }

    /** Для проверки: положить сообщение как есть (без события и без письма в исходящих). */
    public Messages put(Message message) { store.putMessage(message); return this; }

    /**
     * Написать в заявку. Ответ письмом ({@link MessageKind#EMAIL}) ставит письмо в исходящие на почту обратившегося;
     * его номер — в {@code outbox} сообщения. Сообщение поднимает версию заявки и пишет событие {@code MESSAGE}
     * (заметка — {@code NOTE}); статус заявки ядро не трогает, согласия клиента не проверяет.
     *
     * <p>Отказы: нет заявки — {@link TicketNotFound}, стёрта — {@link TicketErased}, слита — {@link TicketMerged},
     * закрыта — {@link TicketClosed}. Сбой почтового шлюза при ответе письмом — {@link MailGatewayDown}, и тогда не
     * записано ничего.
     */
    public Message post(long ticket, MessageKind kind, String author, String text) {
        log.add("post " + ticket + " " + kind);
        return store.post(ticket, kind, author, text);
    }

    /** Все сообщения заявки по номеру (у слитого дубля — пусто: его сообщения в основной). */
    public List<Message> of(long ticket) {
        log.add("messages " + ticket);
        return store.thread(ticket);
    }

    /** Сообщения заявки с номером больше {@code afterId}, по номеру. */
    public List<Message> after(long ticket, long afterId) {
        log.add("messages-after " + ticket + " " + afterId);
        return store.thread(ticket).stream().filter(m -> m.id() > afterId).toList();
    }

    /** Сообщение по номеру; нет такого — {@link MessageNotFound}. */
    public Message message(long id) {
        log.add("message " + id);
        return store.message(id);
    }

    /**
     * Подписка на новые сообщения всех заявок (и первое сообщение новой заявки): слушатель получает сообщение после
     * того, как оно записано, в потоке того, кто писал.
     */
    public Subscription subscribe(Consumer<Message> listener) {
        log.add("subscribe-messages");
        return store.messageListeners.add(listener);
    }

    /** Для проверки: сколько подписок на сообщения открыто. */
    public int subscribers() { return store.messageListeners.size(); }
}
