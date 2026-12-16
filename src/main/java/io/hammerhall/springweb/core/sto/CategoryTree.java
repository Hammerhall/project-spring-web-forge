package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Дерево разделов каталога: у раздела — подразделы любой глубины. Короткое имя ({@code slug}) уникально среди
 * соседей, но не во всём дереве: «wireless» бывает и у наушников, и у колонок. Соседи идут по возрастанию
 * {@code id}.
 */
public final class CategoryTree {

    /** Раздел; {@code parent == null} — раздел верхнего уровня. */
    public record Category(long id, String slug, String title, Long parent) {}

    /** Пункт меню сайта: раздел и его подразделы. */
    public record MenuItem(String slug, String title, List<MenuItem> children) {}

    /** Меню сайта: разделы верхнего уровня с подразделами. */
    public record Menu(List<MenuItem> items) {}

    /** Раздел по пути: сам раздел, путь к нему от верхнего уровня (вместе с ним) и его подразделы. */
    public record Section(Category category, List<Category> trail, List<Category> children) {}

    private final Map<Long, Category> byId = new TreeMap<>();
    private final CallLog log;

    public CategoryTree(CallLog log) { this.log = log; }

    /** Для проверки: положить раздел (родитель может прийти позже). */
    public synchronized CategoryTree put(Category category) { byId.put(category.id(), category); return this; }

    /** Меню сайта — всё дерево. Журнал: {@code menu}. */
    public synchronized Menu menu() {
        log.add("menu");
        return new Menu(items(null));
    }

    /**
     * Раздел по пути коротких имён от верхнего уровня: {@code [audio, headphones, wireless]}. Нет такого пути
     * (пустой список, пустое или чужое имя) — {@link NotFound} {@code CATEGORY}. Журнал:
     * {@code section audio/headphones/wireless}.
     */
    public synchronized Section section(List<String> slugs) {
        String path = String.join("/", slugs);
        log.add("section " + path);
        if (slugs.isEmpty()) throw new NotFound(NotFound.Kind.CATEGORY, path);
        Long parent = null;
        List<Category> trail = new ArrayList<>();
        for (String slug : slugs) {
            Long under = parent;
            Category next = byId.values().stream()
                    .filter(c -> Objects.equals(c.parent(), under) && c.slug().equals(slug))
                    .findFirst().orElseThrow(() -> new NotFound(NotFound.Kind.CATEGORY, path));
            trail.add(next);
            parent = next.id();
        }
        return new Section(trail.getLast(), List.copyOf(trail), children(parent));
    }

    /** Раздел по номеру; нет — {@link NotFound} {@code CATEGORY}. Журнал: {@code category 12}. */
    public synchronized Category category(long id) {
        log.add("category " + id);
        return get(id);
    }

    /**
     * Путь раздела от верхнего уровня до него самого — для «хлебных крошек». Дорого: ядро обходит дерево заново.
     * Журнал: {@code path 12}.
     */
    public synchronized List<Category> path(long id) {
        log.add("path " + id);
        List<Category> path = new ArrayList<>();
        for (Category c = get(id); c != null; c = c.parent() == null ? null : get(c.parent())) path.add(c);
        Collections.reverse(path);
        return List.copyOf(path);
    }

    /**
     * Перенести раздел под другого родителя ({@code null} — на верхний уровень) вместе с подразделами. В себя или в
     * свой подраздел — {@link CategoryCycle}. Журнал: {@code move 12 4}.
     */
    public synchronized Category move(long id, Long parent) {
        log.add("move " + id + " " + parent);
        Category c = get(id);
        if (parent != null) {
            for (Category p = get(parent); p != null; p = p.parent() == null ? null : get(p.parent())) {
                if (p.id() == id) throw new CategoryCycle(id, parent);
            }
        }
        Category moved = new Category(c.id(), c.slug(), c.title(), parent);
        byId.put(id, moved);
        return moved;
    }

    private Category get(long id) {
        Category c = byId.get(id);
        if (c == null) throw new NotFound(NotFound.Kind.CATEGORY, id);
        return c;
    }

    private List<Category> children(Long parent) {
        return byId.values().stream().filter(c -> Objects.equals(c.parent(), parent))
                .sorted(Comparator.comparingLong(Category::id)).toList();
    }

    private List<MenuItem> items(Long parent) {
        return children(parent).stream().map(c -> new MenuItem(c.slug(), c.title(), items(c.id()))).toList();
    }
}
