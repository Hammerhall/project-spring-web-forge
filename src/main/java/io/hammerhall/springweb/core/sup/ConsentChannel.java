package io.hammerhall.springweb.core.sup;

import java.util.Locale;

/** Канал, на связь по которому клиент даёт согласие: почта, СМС, звонок. */
public enum ConsentChannel {
    EMAIL, SMS, CALL;

    /** По имени без учёта регистра: {@code "sms"} → {@code SMS}; незнакомое — {@link UnknownChannel}. */
    public static ConsentChannel of(String name) {
        if (name != null) {
            for (ConsentChannel channel : values()) {
                if (channel.name().equals(name.toUpperCase(Locale.ROOT))) return channel;
            }
        }
        throw new UnknownChannel(name);
    }
}
