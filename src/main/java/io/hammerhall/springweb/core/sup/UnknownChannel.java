package io.hammerhall.springweb.core.sup;

/** Незнакомый канал связи. */
public final class UnknownChannel extends SupportRefusal {
    private final String channel;

    public UnknownChannel(String channel) {
        super("незнакомый канал: " + channel);
        this.channel = channel;
    }

    public String channel() { return channel; }
}
