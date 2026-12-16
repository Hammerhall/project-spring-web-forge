package io.hammerhall.springweb.core.auc;

import java.util.List;

/**
 * Мастер или мануфактура в справочнике дома. {@code name} — имя целиком, как его пишет дом; у мастера есть и части
 * ({@code givenName}, {@code familyName}), у мануфактуры — {@code null}. Годы жизни мастера — {@code born}/{@code died}
 * ({@code died == null} — жив или неизвестно); школы — перечнем. Клейма и годы мастерской ({@code marks},
 * {@code workshopFrom}/{@code workshopTo}) — у фарфора и серебра. {@code version} ведёт ядро.
 */
public record Maker(long id, Kind kind, String name, String givenName, String familyName, Integer born, Integer died,
                    List<String> schools, List<String> marks, Integer workshopFrom, Integer workshopTo, long version) {

    public enum Kind { ARTIST, MANUFACTORY }

    /** Мастер без клейм и мастерской; версия 1. */
    public static Maker artist(long id, String givenName, String familyName, Integer born, Integer died,
                               List<String> schools) {
        return new Maker(id, Kind.ARTIST, givenName + " " + familyName, givenName, familyName, born, died,
                List.copyOf(schools), List.of(), null, null, 1);
    }

    /** Мануфактура с клеймами и годами работы; версия 1. */
    public static Maker manufactory(long id, String name, List<String> marks, Integer workshopFrom, Integer workshopTo) {
        return new Maker(id, Kind.MANUFACTORY, name, null, null, null, null, List.of(), List.copyOf(marks),
                workshopFrom, workshopTo, 1);
    }

    public Maker withVersion(long v) {
        return new Maker(id, kind, name, givenName, familyName, born, died, schools, marks, workshopFrom, workshopTo, v);
    }
}
