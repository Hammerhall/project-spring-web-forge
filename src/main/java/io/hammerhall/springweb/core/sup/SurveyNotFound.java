package io.hammerhall.springweb.core.sup;

/** Опроса с таким токеном не рассылали. */
public final class SurveyNotFound extends SupportRefusal {
    private final String token;

    public SurveyNotFound(String token) {
        super("опрос не найден: " + token);
        this.token = token;
    }

    public String token() { return token; }
}
