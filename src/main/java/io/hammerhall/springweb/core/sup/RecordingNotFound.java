package io.hammerhall.springweb.core.sup;

/** Записи этого разговора нет (не было или уже удалена). */
public final class RecordingNotFound extends SupportRefusal {
    private final long call;

    public RecordingNotFound(long call) {
        super("записи разговора нет: " + call);
        this.call = call;
    }

    public long call() { return call; }
}
