package io.hammerhall.springweb.core.auc;

/** Отказ ядра: правило дома не дало сделать действие. */
public abstract class AuctionRefusal extends RuntimeException {
    protected AuctionRefusal(String message) { super(message, null, false, false); }
}
