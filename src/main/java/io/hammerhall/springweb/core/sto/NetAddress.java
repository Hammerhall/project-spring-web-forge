package io.hammerhall.springweb.core.sto;

import java.net.InetAddress;
import java.util.regex.Pattern;

/**
 * Адрес компьютера в сети — IPv4 или IPv6. Два адреса равны, если это один и тот же адрес, как бы его ни записали;
 * {@code toString()} всегда даёт одну и ту же запись. По сети класс ничего не спрашивает.
 */
public final class NetAddress {

    private static final Pattern V4 = Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})");
    private static final Pattern V6 = Pattern.compile("[0-9a-fA-F:.]*:[0-9a-fA-F:.]*");

    private final InetAddress address;

    private NetAddress(InetAddress address) { this.address = address; }

    /**
     * Прочитать адрес: {@code 203.0.113.7}, {@code 2001:db8::7}.
     *
     * @throws IllegalArgumentException это не адрес: имя, пустая строка, посторонний текст
     */
    public static NetAddress parse(String text) {
        if (text == null || !V4.matcher(text).matches() && !V6.matcher(text).matches()) {
            throw new IllegalArgumentException("Не адрес: " + text);
        }
        return new NetAddress(InetAddress.ofLiteral(text));
    }

    @Override public boolean equals(Object other) { return other instanceof NetAddress that && address.equals(that.address); }

    @Override public int hashCode() { return address.hashCode(); }

    @Override public String toString() { return address.getHostAddress(); }
}
