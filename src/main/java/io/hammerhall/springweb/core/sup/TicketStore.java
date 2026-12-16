package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.sup.Outbox.DeliveryEvent;
import io.hammerhall.springweb.core.sup.Outbox.DeliveryStatus;
import io.hammerhall.springweb.core.sup.Outbox.OutboxChannel;
import io.hammerhall.springweb.core.sup.Outbox.OutboxMessage;
import io.hammerhall.springweb.core.sup.Tickets.StatusChange;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Хранилище заявок, сообщений, журнала событий и исходящих — одно на {@link Tickets}, {@link Messages},
 * {@link TicketJournal}, {@link Outbox}. Всё под одним замком; слушатели получают события после того, как изменение
 * записано и замок отпущен. В журнал обращений не пишет — это делают службы.
 */
final class TicketStore {

    private final Object lock = new Object();
    private final SupportClock clock;

    private final Map<Long, Ticket> tickets = new HashMap<>();
    private final Set<Long> erased = new HashSet<>();
    private final Map<Long, List<StatusChange>> histories = new HashMap<>();
    private final Map<Long, List<Message>> threads = new HashMap<>();
    private final Map<Long, Message> messages = new HashMap<>();
    private final List<TicketEvent> events = new ArrayList<>();
    private final Map<Long, OutboxMessage> letters = new HashMap<>();
    private final Map<Long, List<DeliveryEvent>> deliveries = new HashMap<>();
    private final Map<Long, Long> inboxVersions = new HashMap<>();

    final Listeners<TicketEvent> eventListeners = new Listeners<>();
    final Listeners<Message> messageListeners = new Listeners<>();

    private long nextNumber = 1001;
    private long nextMessage = 1;
    private long nextSeq = 1;
    private long nextLetter = 1;
    private int mailFailures;
    private Tickets.DueRule dueRule = Tickets.DueRule.none();
    private volatile Gate scrubGate = Gate.open();

    TicketStore(SupportClock clock) { this.clock = clock; }

    // ================================================================ настройка проверкой

    void numbersFrom(long next) { synchronized (lock) { nextNumber = next; } }
    void eventsFrom(long next) { synchronized (lock) { nextSeq = next; } }
    void dueRule(Tickets.DueRule rule) { synchronized (lock) { dueRule = rule; } }
    void scrubGate(Gate gate) { scrubGate = gate; }
    void failMail(int times) { synchronized (lock) { mailFailures = times; } }

    void put(Ticket ticket) {
        synchronized (lock) {
            tickets.put(ticket.number(), ticket);
            erased.remove(ticket.number());
            histories.put(ticket.number(), new ArrayList<>(List.of(
                    new StatusChange(ticket.createdAt(), null, ticket.status(), "seed"))));
            threads.computeIfAbsent(ticket.number(), n -> new ArrayList<>());
        }
    }

    void putErased(long number) {
        synchronized (lock) {
            tickets.remove(number);
            histories.remove(number);
            threads.remove(number);
            erased.add(number);
        }
    }

    void putMessage(Message message) {
        synchronized (lock) {
            List<Message> thread = threads.computeIfAbsent(message.ticket(), n -> new ArrayList<>());
            thread.removeIf(m -> m.id() == message.id());
            thread.add(message);
            thread.sort(Comparator.comparingLong(Message::id));
            messages.put(message.id(), message);
            nextMessage = Math.max(nextMessage, message.id() + 1);
        }
    }

    void putLetter(OutboxMessage letter) {
        synchronized (lock) {
            letters.put(letter.id(), letter);
            deliveries.put(letter.id(), new ArrayList<>(List.of(new DeliveryEvent(letter.statusAt(), letter.status(), null))));
            nextLetter = Math.max(nextLetter, letter.id() + 1);
        }
    }

    // ================================================================ чтение заявок

    Ticket ticket(long number) { synchronized (lock) { return read(number); } }

    List<StatusChange> history(long number) {
        synchronized (lock) {
            read(number);
            return List.copyOf(histories.get(number));
        }
    }

    List<Ticket> filter(Predicate<Ticket> keep, Comparator<Ticket> order) {
        synchronized (lock) {
            return tickets.values().stream().filter(keep).sorted(order).toList();
        }
    }

    long inboxVersion(long operator) { synchronized (lock) { return inboxVersions.getOrDefault(operator, 0L); } }

    // ================================================================ изменения заявок

    Ticket open(TicketDraft draft, String actor) {
        Ticket result;
        synchronized (lock) {
            while (tickets.containsKey(nextNumber) || erased.contains(nextNumber)) nextNumber++;
            long number = nextNumber++;
            Instant now = clock.now();
            Instant due = dueRule.firstResponseDue(draft, now);
            result = new Ticket(number, draft.brand(), draft.queue(), draft.channel(), draft.requester(), draft.subject(),
                    TicketStatus.NEW, draft.priority(), null, draft.tags(), List.of(), draft.fields(), now, now, due, null, 1);
            tickets.put(number, result);
            histories.put(number, new ArrayList<>(List.of(new StatusChange(now, null, TicketStatus.NEW, actor))));
            threads.put(number, new ArrayList<>());
            Long first = null;
            if (draft.text() != null) {
                first = newMessage(number, MessageKind.CUSTOMER, draft.requester().customer(), draft.text(), now, null).id();
            }
            event(result, EventKind.OPENED, actor, null, first, null, now);
        }
        flush();
        return result;
    }

    Ticket setStatus(long number, TicketStatus status, String actor) {
        Objects.requireNonNull(status, "status");
        return change(number, actor, EventKind.STATUS, row -> row.status = status);
    }

    Ticket assign(long number, Long operator, String actor) {
        return change(number, actor, EventKind.ASSIGNED, row -> row.assignee = operator);
    }

    Ticket move(long number, String queue, String actor) {
        Ticket result;
        synchronized (lock) {
            Ticket before = live(number);
            Row row = new Row(before);
            row.queue = queue;
            result = commit(before, row, EventKind.MOVED, actor, before.queue(), null, null, clock.now());
        }
        flush();
        return result;
    }

    Ticket editCard(long number, Tickets.TicketCard card, String actor) {
        Objects.requireNonNull(card.priority(), "priority");
        return change(number, actor, EventKind.UPDATED, row -> {
            row.priority = card.priority();
            row.assignee = card.assignee();
            row.tags = card.tags();
        });
    }

    Ticket replaceProperties(long number, Tickets.TicketProperties properties, String actor) {
        Objects.requireNonNull(properties.priority(), "priority");
        return change(number, actor, EventKind.UPDATED, row -> {
            row.priority = properties.priority();
            row.tags = properties.tags();
            row.watchers = properties.watchers();
            row.fields = properties.fields();
        });
    }

    Ticket merge(long duplicate, long main, String actor) {
        Ticket result;
        synchronized (lock) {
            Ticket dup = read(duplicate);
            Ticket into = read(main);
            if (duplicate == main) throw new MergeIntoItself(duplicate);
            if (dup.mergedInto() != null) throw new TicketMerged(duplicate, dup.mergedInto());
            if (into.mergedInto() != null) throw new TicketMerged(main, into.mergedInto());
            if (into.status() == TicketStatus.CLOSED) throw new TicketClosed(main);
            Instant now = clock.now();

            List<Message> moved = threads.put(duplicate, new ArrayList<>());
            List<Message> target = threads.computeIfAbsent(main, n -> new ArrayList<>());
            for (Message m : moved == null ? List.<Message>of() : moved) {
                Message rehomed = new Message(m.id(), main, m.kind(), m.author(), m.text(), m.at(), m.outbox());
                target.add(rehomed);
                messages.put(rehomed.id(), rehomed);
            }
            target.sort(Comparator.comparingLong(Message::id));

            Row dupRow = new Row(dup);
            dupRow.mergedInto = main;
            dupRow.status = TicketStatus.CLOSED;
            commit(dup, dupRow, EventKind.MERGED_INTO, actor, null, null, main, now);

            Row mainRow = new Row(into);
            mainRow.tags = union(into.tags(), dup.tags());
            mainRow.watchers = union(into.watchers(), dup.watchers());
            result = commit(into, mainRow, EventKind.ABSORBED, actor, null, null, duplicate, now);
        }
        flush();
        return result;
    }

    Ticket scrub(long number) {
        synchronized (lock) { read(number); }
        scrubGate.pass();
        Ticket result;
        synchronized (lock) {
            Ticket before = read(number);
            Instant now = clock.now();
            List<Message> thread = threads.computeIfAbsent(number, n -> new ArrayList<>());
            thread.replaceAll(m -> {
                Message clean = new Message(m.id(), m.ticket(), m.kind(), m.author(), null, m.at(), m.outbox());
                messages.put(clean.id(), clean);
                return clean;
            });
            letters.replaceAll((id, l) -> l.ticket() != number ? l
                    : new OutboxMessage(l.id(), l.ticket(), l.channel(), null, null, l.status(), l.createdAt(), l.statusAt()));
            Row row = new Row(before);
            row.requester = Requester.of(before.requester().customer());
            row.subject = null;
            result = commit(before, row, EventKind.SCRUBBED, "system", null, null, null, now);
        }
        flush();
        return result;
    }

    void erase(long number) {
        synchronized (lock) {
            Ticket before = read(number);
            Instant now = clock.now();
            List<Message> thread = threads.remove(number);
            if (thread != null) thread.forEach(m -> messages.remove(m.id()));
            letters.values().removeIf(l -> {
                if (l.ticket() != number) return false;
                deliveries.remove(l.id());
                return true;
            });
            histories.remove(number);
            tickets.remove(number);
            erased.add(number);
            bumpInbox(before.assignee());
            TicketEvent event = new TicketEvent(nextSeq++, number, EventKind.ERASED, now, "system", 0, null, null, null,
                    null, null);
            events.add(event);
            eventListeners.enqueue(event);
        }
        flush();
    }

    /**
     * Действия макроса над заявкой — все под одним замком, по порядку: сначала ответ по шаблону ({@code reply}, если
     * есть), затем действия. Каждое действие — своё изменение и своё событие; тег, который уже есть, не добавляется.
     */
    Ticket runMacro(long number, String reply, List<MacroAction> actions, String actor) {
        Ticket result;
        synchronized (lock) {
            Ticket t = live(number);
            if (t.status() == TicketStatus.CLOSED) throw new TicketClosed(number);
            Instant now = clock.now();
            if (reply != null) t = reply(t, reply, actor, now);
            for (MacroAction action : actions) {
                Row row = new Row(t);
                t = switch (action) {
                    case MacroAction.Reply r -> reply(t, r.text(), actor, now);
                    case MacroAction.SetStatus s -> {
                        row.status = s.status();
                        yield commit(t, row, EventKind.STATUS, actor, null, null, null, now);
                    }
                    case MacroAction.AddTag g -> {
                        if (t.tags().contains(g.tag())) yield t;
                        row.tags = union(t.tags(), List.of(g.tag()));
                        yield commit(t, row, EventKind.UPDATED, actor, null, null, null, now);
                    }
                    case MacroAction.MoveToQueue m -> {
                        row.queue = m.queue();
                        yield commit(t, row, EventKind.MOVED, actor, t.queue(), null, null, now);
                    }
                };
            }
            result = t;
        }
        flush();
        return result;
    }

    private Ticket reply(Ticket t, String text, String actor, Instant now) {
        Message message = newMessage(t.number(), MessageKind.CHAT, actor, text, now, null);
        return commit(t, new Row(t), EventKind.MESSAGE, actor, null, message.id(), null, now);
    }

    // ================================================================ сообщения

    Message post(long ticket, MessageKind kind, String author, String text) {
        Objects.requireNonNull(kind, "kind");
        Message result;
        synchronized (lock) {
            Ticket before = live(ticket);
            if (before.status() == TicketStatus.CLOSED) throw new TicketClosed(ticket);
            if (kind == MessageKind.EMAIL && mailFailures > 0) {
                mailFailures--;
                throw new MailGatewayDown(ticket);
            }
            Instant now = clock.now();
            Long letter = kind == MessageKind.EMAIL
                    ? newLetter(ticket, OutboxChannel.EMAIL, before.requester().email(), text, now).id() : null;
            result = newMessage(ticket, kind, author, text, now, letter);
            commit(before, new Row(before), kind == MessageKind.NOTE ? EventKind.NOTE : EventKind.MESSAGE, author, null,
                    result.id(), null, now);
        }
        flush();
        return result;
    }

    List<Message> thread(long ticket) {
        synchronized (lock) {
            read(ticket);
            return List.copyOf(threads.getOrDefault(ticket, List.of()));
        }
    }

    Message message(long id) {
        synchronized (lock) {
            Message message = messages.get(id);
            if (message == null) throw new MessageNotFound(id);
            return message;
        }
    }

    // ================================================================ журнал

    List<TicketEvent> events(Predicate<TicketEvent> keep, long afterSeq, int limit) {
        synchronized (lock) {
            return events.stream().filter(e -> e.seq() > afterSeq).filter(keep).limit(Math.max(0, limit)).toList();
        }
    }

    long lastSeq() { synchronized (lock) { return events.isEmpty() ? 0 : events.getLast().seq(); } }

    // ================================================================ исходящие

    OutboxMessage enqueue(long ticket, OutboxChannel channel, String to, String text) {
        synchronized (lock) {
            read(ticket);
            if (channel == OutboxChannel.EMAIL && mailFailures > 0) {
                mailFailures--;
                throw new MailGatewayDown(ticket);
            }
            return newLetter(ticket, channel, to, text, clock.now());
        }
    }

    OutboxMessage letter(long id) {
        synchronized (lock) {
            OutboxMessage letter = letters.get(id);
            if (letter == null) throw new OutboxMessageNotFound(id);
            return letter;
        }
    }

    List<OutboxMessage> letters(long ticket) {
        synchronized (lock) {
            return letters.values().stream().filter(l -> l.ticket() == ticket)
                    .sorted(Comparator.comparingLong(OutboxMessage::id)).toList();
        }
    }

    List<DeliveryEvent> deliveries(long id) {
        synchronized (lock) {
            letter(id);
            return List.copyOf(deliveries.get(id));
        }
    }

    OutboxMessage setDelivery(long id, DeliveryStatus status, Instant at, String reason) {
        synchronized (lock) {
            OutboxMessage l = letter(id);
            OutboxMessage next = new OutboxMessage(l.id(), l.ticket(), l.channel(), l.to(), l.text(), status, l.createdAt(), at);
            letters.put(id, next);
            deliveries.get(id).add(new DeliveryEvent(at, status, reason));
            return next;
        }
    }

    void noteDelivery(long id, DeliveryStatus status, Instant at, String reason) {
        synchronized (lock) {
            letter(id);
            deliveries.get(id).add(new DeliveryEvent(at, status, reason));
        }
    }

    // ================================================================ внутреннее

    /** Не было — {@link TicketNotFound}, стёрта — {@link TicketErased}; слитая отдаётся как есть. */
    private Ticket read(long number) {
        if (erased.contains(number)) throw new TicketErased(number);
        Ticket ticket = tickets.get(number);
        if (ticket == null) throw new TicketNotFound(number);
        return ticket;
    }

    /** Как {@link #read}, но слитую менять нельзя — {@link TicketMerged}. */
    Ticket live(long number) {
        synchronized (lock) {
            Ticket ticket = read(number);
            if (ticket.mergedInto() != null) throw new TicketMerged(number, ticket.mergedInto());
            return ticket;
        }
    }

    private Ticket change(long number, String actor, EventKind kind, java.util.function.Consumer<Row> edit) {
        Ticket result;
        synchronized (lock) {
            Ticket before = live(number);
            Row row = new Row(before);
            edit.accept(row);
            result = commit(before, row, kind, actor, null, null, null, clock.now());
        }
        flush();
        return result;
    }

    /** Записать новое состояние заявки: версия +1, время изменения, история статусов, ящики операторов, событие. */
    private Ticket commit(Ticket before, Row row, EventKind kind, String actor, String previousQueue, Long message,
                          Long other, Instant now) {
        row.version = before.version() + 1;
        row.updatedAt = now;
        Ticket after = row.toTicket();
        tickets.put(after.number(), after);
        if (before.status() != after.status()) {
            histories.computeIfAbsent(after.number(), n -> new ArrayList<>())
                    .add(new StatusChange(now, before.status(), after.status(), actor));
        }
        bumpInbox(before.assignee());
        if (!Objects.equals(before.assignee(), after.assignee())) bumpInbox(after.assignee());
        event(after, kind, actor, previousQueue, message, other, now);
        return after;
    }

    private void event(Ticket ticket, EventKind kind, String actor, String previousQueue, Long message, Long other,
                       Instant now) {
        TicketEvent event = new TicketEvent(nextSeq++, ticket.number(), kind, now, actor, ticket.version(), ticket.status(),
                ticket.queue(), previousQueue, message, other);
        events.add(event);
        eventListeners.enqueue(event);
    }

    private void bumpInbox(Long operator) {
        if (operator != null) inboxVersions.merge(operator, 1L, Long::sum);
    }

    private Message newMessage(long ticket, MessageKind kind, String author, String text, Instant now, Long letter) {
        Message message = new Message(nextMessage++, ticket, kind, author, text, now, letter);
        threads.computeIfAbsent(ticket, n -> new ArrayList<>()).add(message);
        messages.put(message.id(), message);
        messageListeners.enqueue(message);
        return message;
    }

    private OutboxMessage newLetter(long ticket, OutboxChannel channel, String to, String text, Instant now) {
        OutboxMessage letter = new OutboxMessage(nextLetter++, ticket, channel, to, text, DeliveryStatus.QUEUED, now, now);
        letters.put(letter.id(), letter);
        deliveries.put(letter.id(), new ArrayList<>(List.of(new DeliveryEvent(now, DeliveryStatus.QUEUED, null))));
        return letter;
    }

    private void flush() {
        eventListeners.drain();
        messageListeners.drain();
    }

    private static List<String> union(List<String> first, List<String> second) {
        Set<String> all = new LinkedHashSet<>(first);
        all.addAll(second);
        return List.copyOf(all);
    }

    static Map<TicketStatus, Integer> zeroCounts() {
        Map<TicketStatus, Integer> counts = new EnumMap<>(TicketStatus.class);
        for (TicketStatus status : TicketStatus.values()) counts.put(status, 0);
        return counts;
    }

    /** Изменяемая копия заявки — только внутри замка. */
    private static final class Row {
        final long number;
        final String brand;
        String queue;
        final Channel channel;
        Requester requester;
        String subject;
        TicketStatus status;
        Priority priority;
        Long assignee;
        List<String> tags;
        List<String> watchers;
        Map<String, String> fields;
        final Instant createdAt;
        Instant updatedAt;
        final Instant firstResponseDue;
        Long mergedInto;
        long version;

        Row(Ticket t) {
            number = t.number(); brand = t.brand(); queue = t.queue(); channel = t.channel(); requester = t.requester();
            subject = t.subject(); status = t.status(); priority = t.priority(); assignee = t.assignee();
            tags = t.tags(); watchers = t.watchers(); fields = new LinkedHashMap<>(t.fields()); createdAt = t.createdAt();
            updatedAt = t.updatedAt(); firstResponseDue = t.firstResponseDue(); mergedInto = t.mergedInto();
            version = t.version();
        }

        Ticket toTicket() {
            return new Ticket(number, brand, queue, channel, requester, subject, status, priority, assignee, tags, watchers,
                    fields, createdAt, updatedAt, firstResponseDue, mergedInto, version);
        }
    }
}
