package io.hammerhall.springweb.core.sup;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Заявка, которую служба передаёт подрядчику — мастерской.
 *
 * @param ticketNumber номер заявки
 * @param urgency      насколько срочно
 * @param spendLimit   сколько мастерская может потратить, не спрашивая
 * @param replyBy      когда ждём ответ
 * @param clientPhone  телефон клиента; {@code null} — клиент его не оставил
 * @param internalNote заметка оператора для своих; {@code null} — заметки нет
 */
public record HandedTicket(long ticketNumber, Urgency urgency, BigDecimal spendLimit, LocalDate replyBy, String clientPhone,
                           String internalNote) {

    /** Срочность; {@code toString()} — слово для экрана оператора. */
    public enum Urgency {
        USUAL("обычная"), TODAY("сегодня"), NOW("немедленно");

        private final String word;

        Urgency(String word) { this.word = word; }

        @Override
        public String toString() { return word; }
    }
}
