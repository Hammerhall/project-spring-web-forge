package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Опрос NPS «порекомендуете ли бренд друзьям» — оценка от 0 до 10. Ядро считает итог бренда по всем ответам:
 * NPS = доля сторонников (9–10) минус доля критиков (0–6), в процентах, округлённо.
 */
public final class NpsSurvey {

    /** Группа ответившего: сторонник (9–10), нейтральный (7–8), критик (0–6). */
    public enum NpsGroup { PROMOTER, PASSIVE, DETRACTOR }

    /** Итог приёма ответа: номер ответа, кто и что ответил, его группа, сколько ответов у бренда и NPS бренда. */
    public record NpsReceipt(long id, String client, String brand, int score, NpsGroup group, int responses, int nps,
                             Instant at) {}

    private record Answer(String brand, int score) {}

    private final List<Answer> answers = new CopyOnWriteArrayList<>();
    private final List<String> comments = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final SupportClock clock;

    public NpsSurvey(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: прежние ответы бренда. */
    public NpsSurvey put(String brand, int... scores) {
        for (int score : scores) answers.add(new Answer(brand, score));
        return this;
    }

    /** Принять ответ клиента и вернуть итог. Оценку ядро не проверяет: какая пришла, такая и записана. */
    public synchronized NpsReceipt answer(String client, String brand, int score, String comment) {
        log.add("answer " + client + " " + brand + " " + score);
        answers.add(new Answer(brand, score));
        comments.add(comment);
        List<Answer> ofBrand = answers.stream().filter(a -> a.brand().equals(brand)).toList();
        long promoters = ofBrand.stream().filter(a -> group(a.score()) == NpsGroup.PROMOTER).count();
        long detractors = ofBrand.stream().filter(a -> group(a.score()) == NpsGroup.DETRACTOR).count();
        int nps = (int) Math.round(100.0 * (promoters - detractors) / ofBrand.size());
        return new NpsReceipt(ids.getAndIncrement(), client, brand, score, group(score), ofBrand.size(), nps, clock.now());
    }

    /**
     * Для проверки: комментарии ответов, принятых через {@link #answer}, по порядку приёма — как пришли, пустые и
     * {@code null} тоже (у прежних ответов из {@link #put} комментариев нет). В журнал не пишется.
     */
    public List<String> comments() { return Collections.unmodifiableList(new ArrayList<>(comments)); }

    private static NpsGroup group(int score) {
        if (score >= 9) return NpsGroup.PROMOTER;
        if (score >= 7) return NpsGroup.PASSIVE;
        return NpsGroup.DETRACTOR;
    }
}
