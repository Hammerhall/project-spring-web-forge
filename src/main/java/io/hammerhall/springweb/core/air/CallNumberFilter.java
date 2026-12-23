package io.hammerhall.springweb.core.air;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * Номер обращения — фильтр HTTP-запросов: читает заголовок {@value #HEADER} и на время запроса называет номер потоку,
 * который запрос обслуживает ({@link CallNumber}).
 */
public final class CallNumberFilter implements Filter {

    /** Заголовок с номером обращения. */
    public static final String HEADER = "X-Call-Number";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        CallNumber.set(((HttpServletRequest) request).getHeader(HEADER));
        try {
            chain.doFilter(request, response);
        } finally {
            CallNumber.clear();
        }
    }
}
