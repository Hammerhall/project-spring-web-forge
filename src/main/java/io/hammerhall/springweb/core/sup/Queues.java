package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Очереди заявок и операторы в них. Состав очередей меняется по смене и при переназначении; ядро помнит, кто когда
 * вошёл в очередь и вышел из неё. Заявки очередей — у {@link Tickets}.
 */
public final class Queues {

    /** Очередь: код, бренд, название, линия; закрытая очередь новых операторов не принимает. */
    public record Queue(String id, String brand, String name, Line line, boolean open) {}

    /** Изменение состава: в момент {@code at} оператор вошёл в очередь ({@code joined}) или вышел из неё. */
    public record MembershipChange(Instant at, long operator, String queue, boolean joined) {}

    private final Map<String, Queue> queues = new ConcurrentHashMap<>();
    private final Map<String, Set<Long>> members = new ConcurrentHashMap<>();
    private final List<MembershipChange> changes = new ArrayList<>();
    private final CallLog log;
    private final SupportClock clock;

    public Queues(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить очередь. */
    public Queues put(Queue queue) {
        queues.put(queue.id(), queue);
        members.putIfAbsent(queue.id(), new TreeSet<>());
        return this;
    }

    /** Для проверки: оператор уже в очереди (вошёл в момент по часам ядра). */
    public synchronized Queues member(String queue, long operator) {
        find(queue);
        if (members.get(queue).add(operator)) changes.add(new MembershipChange(clock.now(), operator, queue, true));
        return this;
    }

    /** Очередь по коду; нет такой — {@link QueueNotFound}. */
    public Queue queue(String id) {
        log.add("queue " + id);
        return find(id);
    }

    /** Все очереди по коду. */
    public List<Queue> all() {
        log.add("queues");
        return queues.values().stream().sorted(Comparator.comparing(Queue::id)).toList();
    }

    /** Очереди бренда по коду. */
    public List<Queue> ofBrand(String brand) {
        log.add("queues " + brand);
        return queues.values().stream().filter(q -> q.brand().equals(brand)).sorted(Comparator.comparing(Queue::id)).toList();
    }

    /** Закрыть очередь для новых операторов. */
    public Queue close(String id) {
        log.add("close-queue " + id);
        return reopen0(id, false);
    }

    /** Открыть очередь снова. */
    public Queue reopen(String id) {
        log.add("reopen-queue " + id);
        return reopen0(id, true);
    }

    /** Операторы очереди сейчас, по номеру. */
    public synchronized List<Long> members(String id) {
        log.add("members " + id);
        find(id);
        return List.copyOf(members.get(id));
    }

    /** Добавить оператора в очередь: нет очереди — {@link QueueNotFound}, закрыта — {@link QueueClosed}, уже там — {@link AlreadyMember}. */
    public synchronized Queue join(String id, long operator) {
        log.add("join " + id + " " + operator);
        Queue queue = find(id);
        if (!queue.open()) throw new QueueClosed(id);
        if (!members.get(id).add(operator)) throw new AlreadyMember(id, operator);
        changes.add(new MembershipChange(clock.now(), operator, id, true));
        return queue;
    }

    /** Вывести оператора из очереди: нет очереди — {@link QueueNotFound}, его там нет — {@link NotMember}. */
    public synchronized Queue leave(String id, long operator) {
        log.add("leave " + id + " " + operator);
        Queue queue = find(id);
        if (!members.get(id).remove(operator)) throw new NotMember(id, operator);
        changes.add(new MembershipChange(clock.now(), operator, id, false));
        return queue;
    }

    /** Очереди, в которых оператор сейчас, по коду. */
    public synchronized Set<String> queuesOf(long operator) {
        log.add("queues-of " + operator);
        Set<String> result = new TreeSet<>();
        members.forEach((queue, ops) -> { if (ops.contains(operator)) result.add(queue); });
        return Set.copyOf(result);
    }

    /** Все изменения состава с участием оператора, по времени. */
    public synchronized List<MembershipChange> history(long operator) {
        log.add("membership " + operator);
        return changes.stream().filter(c -> c.operator() == operator).toList();
    }

    private synchronized Queue reopen0(String id, boolean open) {
        Queue queue = find(id);
        Queue next = new Queue(queue.id(), queue.brand(), queue.name(), queue.line(), open);
        queues.put(id, next);
        return next;
    }

    private Queue find(String id) {
        Queue queue = id == null ? null : queues.get(id);
        if (queue == null) throw new QueueNotFound(id);
        return queue;
    }
}
