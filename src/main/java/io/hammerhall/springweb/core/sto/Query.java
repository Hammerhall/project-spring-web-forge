package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Разобранное условие поиска — то, что ядро принимает вместо строки. Строку в условие превращает тот, кто
 * ищет; поля, которые знает служба, и их виды — в её {@code FIELDS}.
 *
 * <ul>
 *   <li>{@link Text} — слово или фраза: ищется в тексте записи (название товара; покупатель и состав заказа);</li>
 *   <li>{@link Match} — текстовое поле равно значению, без учёта регистра: {@code brand = "asus"};</li>
 *   <li>{@link Compare} — числовое поле сравнивается с числом: {@code price > 1000};</li>
 *   <li>{@link Not} — не выполнено условие; {@link All} — выполнены все; {@link Any} — хотя бы одно.</li>
 * </ul>
 * Поле, которого служба не знает, или поле не того вида ({@code Match} по числу, {@code Compare} по тексту) —
 * {@link IllegalArgumentException} при поиске: такое условие не должно доходить до ядра.
 */
public sealed interface Query {

    /** Вид поля. */
    enum Kind { TEXT, NUMBER }

    /** Сравнение числа: меньше, не больше, равно, не меньше, больше. */
    enum Op { LT, LE, EQ, GE, GT }

    record Text(String text) implements Query {
        public Text { Objects.requireNonNull(text, "text"); }
    }

    record Match(String field, String value) implements Query {
        public Match { Objects.requireNonNull(field, "field"); Objects.requireNonNull(value, "value"); }
    }

    record Compare(String field, Op op, BigDecimal value) implements Query {
        public Compare {
            Objects.requireNonNull(field, "field"); Objects.requireNonNull(op, "op"); Objects.requireNonNull(value, "value");
        }
    }

    record Not(Query query) implements Query {
        public Not { Objects.requireNonNull(query, "query"); }
    }

    record All(List<Query> parts) implements Query {
        public All { parts = List.copyOf(parts); if (parts.isEmpty()) throw new IllegalArgumentException("пустое И"); }
    }

    record Any(List<Query> parts) implements Query {
        public Any { parts = List.copyOf(parts); if (parts.isEmpty()) throw new IllegalArgumentException("пустое ИЛИ"); }
    }
}
