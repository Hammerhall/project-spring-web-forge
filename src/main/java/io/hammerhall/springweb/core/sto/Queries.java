package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Проверка записи на разобранное условие. Внутреннее устройство служб поиска. */
final class Queries {
    private Queries() {}

    /**
     * {@code value} — значение поля записи ({@link String} у текстового, {@link BigDecimal} у числового),
     * {@code text} — где искать слова и фразы.
     */
    static boolean test(Query query, Map<String, Query.Kind> fields, Function<String, Object> value, String text) {
        return switch (query) {
            case Query.Text t -> lower(text).contains(lower(t.text()));
            case Query.Match m -> {
                field(fields, m.field(), Query.Kind.TEXT);
                Object v = value.apply(m.field());
                yield v != null && lower(v.toString()).equals(lower(m.value()));
            }
            case Query.Compare c -> {
                field(fields, c.field(), Query.Kind.NUMBER);
                int cmp = ((BigDecimal) value.apply(c.field())).compareTo(c.value());
                yield switch (c.op()) {
                    case LT -> cmp < 0;
                    case LE -> cmp <= 0;
                    case EQ -> cmp == 0;
                    case GE -> cmp >= 0;
                    case GT -> cmp > 0;
                };
            }
            case Query.Not n -> !test(n.query(), fields, value, text);
            case Query.All a -> a.parts().stream().allMatch(p -> test(p, fields, value, text));
            case Query.Any a -> a.parts().stream().anyMatch(p -> test(p, fields, value, text));
        };
    }

    private static void field(Map<String, Query.Kind> fields, String field, Query.Kind kind) {
        Query.Kind known = fields.get(field);
        if (known == null) throw new IllegalArgumentException("поиск не знает поля " + field);
        if (known != kind) throw new IllegalArgumentException("поле " + field + " — " + known + ", а не " + kind);
    }

    private static String lower(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }
}
