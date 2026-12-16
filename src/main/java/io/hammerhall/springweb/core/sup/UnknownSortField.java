package io.hammerhall.springweb.core.sup;

/** Ядро не умеет сортировать заявки по такому полю. */
public final class UnknownSortField extends SupportRefusal {
    private final String field;

    public UnknownSortField(String field) {
        super("нет такого поля сортировки: " + field);
        this.field = field;
    }

    public String field() { return field; }
}
