package io.hammerhall.springweb.core.sup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;

/**
 * Преобразователь ответа в карточку контакта {@code text/vcard} (vCard 4.0, RFC 6350) — такую карточку телефон добавляет
 * в контакты. Пишет только {@link Card}; из запроса карточку не читает. Строки — в UTF-8, каждая оканчивается
 * {@code \r\n}.
 */
public class VCardFormat extends AbstractHttpMessageConverter<VCardFormat.Card> {

    /** Карточка контакта: имя, должность, рабочий телефон. */
    public record Card(String fullName, String role, String phone) {}

    public VCardFormat() {
        super(new MediaType("text", "vcard", StandardCharsets.UTF_8));
    }

    @Override
    protected boolean supports(Class<?> type) { return Card.class.isAssignableFrom(type); }

    @Override
    public boolean canRead(Class<?> type, MediaType mediaType) { return false; }

    @Override
    protected Card readInternal(Class<? extends Card> type, HttpInputMessage message) {
        throw new HttpMessageNotReadableException("Карточку контакта служба не читает", message);
    }

    @Override
    protected void writeInternal(Card card, HttpOutputMessage message) throws IOException {
        List<String> lines = List.of("BEGIN:VCARD", "VERSION:4.0", "FN:" + text(card.fullName()),
                "ROLE:" + text(card.role()), "TEL;TYPE=work:" + text(card.phone()), "END:VCARD");
        message.getBody().write((String.join("\r\n", lines) + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    /** Текст по правилам vCard: перед запятой, точкой с запятой и обратной чертой — обратная черта, перевод строки — {@code \n}. */
    private static String text(String value) {
        return value.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n");
    }
}
