package io.hammerhall.springweb.core.auc;

import java.time.Instant;

/**
 * Торги дома. Код — строкой ({@code "RU-2612"}): он же в адресах {@code /sales/{code}} и код зала, где торги идут.
 * {@code opensAt}/{@code closesAt} — начало и конец торгов; идут ли они сейчас, решают по часам дома.
 * {@code status} — только решения дома: по плану, перенесены ({@code movedTo} — новый код), отменены
 * ({@code cancelReason}).
 */
public record Sale(String code, String title, String location, Status status, Instant opensAt, Instant closesAt,
                   String movedTo, String cancelReason, long version) {

    public enum Status {
        /** Идут по плану. */
        SCHEDULED,
        /** Перенесены на другую дату под новым кодом {@link Sale#movedTo()}. */
        POSTPONED,
        /** Отменены; причина — {@link Sale#cancelReason()}. */
        CANCELLED
    }

    /** Торги по плану, версия 1. */
    public static Sale scheduled(String code, String title, String location, Instant opensAt, Instant closesAt) {
        return new Sale(code, title, location, Status.SCHEDULED, opensAt, closesAt, null, null, 1);
    }

    /** Те же торги, перенесённые под новый код. */
    public Sale postponedTo(String newCode) {
        return new Sale(code, title, location, Status.POSTPONED, opensAt, closesAt, newCode, null, version + 1);
    }

    /** Те же торги, отменённые по причине. */
    public Sale cancelled(String reason) {
        return new Sale(code, title, location, Status.CANCELLED, opensAt, closesAt, null, reason, version + 1);
    }
}
