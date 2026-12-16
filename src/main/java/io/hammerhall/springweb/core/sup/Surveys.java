package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Опросы после решения заявки, разосланные письмом: у каждого письма свой токен. Оценки — у {@link Csat}. */
public final class Surveys {

    /** Опрос: токен из письма, заявка, бренд, когда разослан, до какого момента принимается. */
    public record Survey(String token, long ticket, String brand, Instant sentAt, Instant expiresAt) {}

    private final Map<String, Survey> surveys = new ConcurrentHashMap<>();
    private final CallLog log;

    public Surveys(CallLog log) { this.log = log; }

    /** Для проверки: разосланный опрос. */
    public Surveys put(Survey survey) { surveys.put(survey.token(), survey); return this; }

    /** Опрос по токену; не рассылали — {@link SurveyNotFound}. */
    public Survey survey(String token) {
        log.add("survey " + token);
        Survey survey = token == null ? null : surveys.get(token);
        if (survey == null) throw new SurveyNotFound(token);
        return survey;
    }
}
