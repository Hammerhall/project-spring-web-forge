package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Схемы салонов по моделям самолётов. Схема — у модели, а не у рейса: у всех рейсов одной модели она одна. Ядро
 * отвечает и по одной модели, и пачкой; каждое обращение — дорогое.
 */
public final class CabinLayouts {

    private final Map<String, List<CabinLayout.Seat>> seats = new ConcurrentHashMap<>();
    private final CallLog log;

    public CabinLayouts(CallLog log) { this.log = log; }

    /** Для проверки: положить схему модели целиком. */
    public CabinLayouts put(CabinLayout layout) {
        seats.put(layout.model(), List.copyOf(layout.seats()));
        return this;
    }

    /**
     * Для проверки: добавить к схеме модели ряды {@code firstRow..lastRow} класса {@code cabin}. {@code letters} —
     * буквы кресел ряда слева направо, пробел — проход: {@code "ABC DEF"}. Крайние буквы — у окна, соседи пробела —
     * у прохода.
     */
    public CabinLayouts rows(String model, Cabin cabin, int firstRow, int lastRow, String letters) {
        String compact = letters.replace(" ", "");
        List<CabinLayout.Seat> added = new ArrayList<>();
        for (int row = firstRow; row <= lastRow; row++) {
            for (int i = 0; i < letters.length(); i++) {
                char letter = letters.charAt(i);
                if (letter == ' ') continue;
                int at = compact.indexOf(letter);
                boolean window = at == 0 || at == compact.length() - 1;
                boolean aisle = (i > 0 && letters.charAt(i - 1) == ' ')
                        || (i + 1 < letters.length() && letters.charAt(i + 1) == ' ');
                added.add(new CabinLayout.Seat(row + String.valueOf(letter), cabin, window, aisle));
            }
        }
        seats.merge(model, List.copyOf(added), (old, more) -> {
            List<CabinLayout.Seat> all = new ArrayList<>(old);
            all.addAll(more);
            return List.copyOf(all);
        });
        return this;
    }

    /** Схема салона модели; нет — {@link LayoutNotFound}. Журнал: {@code layout <модель>}. */
    public CabinLayout layout(String model) {
        log.add("layout " + model);
        return layout0(model);
    }

    /**
     * Схемы нескольких моделей одним обращением: модель — её схема, в порядке запроса; хоть одной нет —
     * {@link LayoutNotFound}. Журнал: {@code layouts <модель>,<модель>} — модели как их передали.
     */
    public Map<String, CabinLayout> layouts(Collection<String> models) {
        log.add("layouts " + Tables.joined(models));
        Map<String, CabinLayout> found = new LinkedHashMap<>();
        for (String model : Tables.copy(models)) found.computeIfAbsent(model, this::layout0);
        return Collections.unmodifiableMap(found);
    }

    private CabinLayout layout0(String model) {
        List<CabinLayout.Seat> list = Tables.find(seats, model);
        if (list == null) throw new LayoutNotFound(model);
        return new CabinLayout(model, list);
    }
}
