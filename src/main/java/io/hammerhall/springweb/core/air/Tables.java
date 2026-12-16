package io.hammerhall.springweb.core.air;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Мелочи хранения: поиск по ключу, которого может не быть, и копии списков. */
final class Tables {

    private Tables() {}

    /** Значение по ключу; ключ {@code null} — значения нет (а не сбой карты). */
    static <K, V> V find(Map<K, V> map, K key) { return key == null ? null : map.get(key); }

    /** Копия только для чтения; {@code null} — пустой список. Элементы {@code null} ядро не отбрасывает. */
    static <T> List<T> copy(Collection<? extends T> list) {
        return list == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(list));
    }

    /** Значения через запятую — для строки журнала обращений. */
    static String joined(Collection<?> values) {
        return values == null ? "" : values.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
