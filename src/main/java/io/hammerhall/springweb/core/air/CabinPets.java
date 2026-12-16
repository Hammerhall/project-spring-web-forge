package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Перевозка животных в салоне: кто летит с пассажирами брони. */
public final class CabinPets {

    /** Животное: номер в брони, вид ({@code "cat"}), кличка, вес вместе с переноской, кг. */
    public record Pet(int id, String kind, String name, BigDecimal kilos) {}

    private final Map<String, List<Pet>> pets = new ConcurrentHashMap<>();
    private final CallLog log;

    public CabinPets(CallLog log) { this.log = log; }

    /** Для проверки: животное в брони. */
    public CabinPets put(String pnr, Pet pet) {
        pets.computeIfAbsent(pnr, p -> new CopyOnWriteArrayList<>()).add(pet);
        return this;
    }

    /** Животные брони; нет — пусто. Журнал: {@code pets <бронь>}. */
    public List<Pet> pets(String pnr) {
        log.add("pets " + pnr);
        List<Pet> list = Tables.find(pets, pnr);
        return list == null ? List.of() : List.copyOf(list);
    }

    /**
     * Снять животное с брони. Снять уже снятое (или которого не было) — можно: ничего не меняется, отказа нет.
     * Журнал: {@code pet-off <бронь> <номер>}.
     */
    public void remove(String pnr, int id) {
        log.add("pet-off " + pnr + " " + id);
        List<Pet> list = Tables.find(pets, pnr);
        if (list != null) list.removeIf(p -> p.id() == id);
    }
}
