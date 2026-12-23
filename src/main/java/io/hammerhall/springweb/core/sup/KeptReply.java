package io.hammerhall.springweb.core.sup;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Запись хранилища {@link ReplyStore} о запросе с ключом. Ответа ещё нет — {@code status} равен {@code 0}.
 *
 * @param request чем этот запрос отличается от других: что сюда писать, решает тот, кто пишет
 * @param since   когда пришёл первый запрос с этим ключом
 * @param status  статус ответа
 * @param headers заголовки ответа
 * @param body    тело ответа, байтами
 */
public record KeptReply(String request, Instant since, int status, Map<String, List<String>> headers, byte[] body) {

    /** Запрос пришёл, ответа ещё нет. */
    public static KeptReply started(String request, Instant since) {
        return new KeptReply(request, since, 0, Map.of(), new byte[0]);
    }

    /** Та же запись, но уже с ответом. */
    public KeptReply answered(int status, Map<String, List<String>> headers, byte[] body) {
        return new KeptReply(request, since, status, headers, body);
    }
}
