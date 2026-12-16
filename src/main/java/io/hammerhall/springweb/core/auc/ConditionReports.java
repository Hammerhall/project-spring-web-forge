package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Отчёты о сохранности лотов. В отчётах для сайта сохранность и реставрации — ключи текстов
 * ({@code condition.good}, {@code restoration.frame}…): переводы лежат в пакетах сообщений задачи. С планшета
 * специалиста приходит обычный текст — ядро хранит, что прислали.
 */
public final class ConditionReports {

    /** Отчёт: сохранность, реставрации, размеры строкой, дата осмотра, кто осматривал, версия (ведёт ядро). */
    public record ConditionReport(int lot, String preservation, List<String> restorations, String dimensions,
                                  LocalDate inspectedOn, String inspector, long version) {}

    private final Map<Integer, ConditionReport> reports = new ConcurrentHashMap<>();
    private final CallLog log;

    public ConditionReports(CallLog log) { this.log = log; }

    /** Для проверки: положить отчёт. */
    public ConditionReports put(ConditionReport r) { reports.put(r.lot(), r); return this; }

    /** Отчёт о лоте. Нет — {@link NoConditionReport}. */
    public ConditionReport report(int lot) {
        log.add("condition " + lot);
        ConditionReport r = reports.get(lot);
        if (r == null) throw new NoConditionReport(lot);
        return r;
    }

    /** Сохранить отчёт целиком, как прислали; номер лота — из адреса, версию ставит ядро. */
    public synchronized ConditionReport save(int lot, ConditionReport report) {
        log.add("condition-save " + lot);
        ConditionReport before = reports.get(lot);
        ConditionReport next = new ConditionReport(lot, report.preservation(),
                report.restorations() == null ? List.of() : List.copyOf(report.restorations()), report.dimensions(),
                report.inspectedOn(), report.inspector(), before == null ? 1 : before.version() + 1);
        reports.put(lot, next);
        return next;
    }
}
