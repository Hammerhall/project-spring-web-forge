package io.hammerhall.springweb.core.air;

/** Нет сбоя (отменённого рейса с предложениями) с таким номером. */
public final class DisruptionNotFound extends AirRefusal {
    private final long disruption;

    public DisruptionNotFound(long disruption) { super("нет сбоя с номером " + disruption); this.disruption = disruption; }

    public long disruption() { return disruption; }
}
