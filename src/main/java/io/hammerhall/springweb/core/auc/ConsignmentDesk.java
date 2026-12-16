package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/** Приём вещей на комиссию в приёмных дома. */
public final class ConsignmentDesk {

    public record Consignment(long id, String department, String office, String item) {}

    private final Set<String> departments;
    private final Set<String> closedOffices;
    private final Set<String> failingOffices;
    private final CallLog log;
    private final AtomicLong ids = new AtomicLong(5_001);

    /** {@code failingOffices} — приёмные, где ядро сейчас падает сбоем ({@link IllegalStateException}). */
    public ConsignmentDesk(CallLog log, Set<String> departments, Set<String> closedOffices, Set<String> failingOffices) {
        this.log = log; this.departments = departments; this.closedOffices = closedOffices; this.failingOffices = failingOffices;
    }

    public Consignment accept(String department, String office, String item) {
        log.add("consign " + department + " " + office);
        if (failingOffices.contains(office)) throw new IllegalStateException("приёмная недоступна: " + office);
        if (!departments.contains(department)) throw new UnknownDepartment(department);
        if (closedOffices.contains(office)) throw new OfficeClosed(office);
        return new Consignment(ids.getAndIncrement(), department, office, item);
    }
}
