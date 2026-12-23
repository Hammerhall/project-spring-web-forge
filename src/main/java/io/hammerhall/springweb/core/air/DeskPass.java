package io.hammerhall.springweb.core.air;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Фильтр HTTP-запросов: стойка называет себя заголовком {@value #DESK}. Назвалась — запрос идёт дальше; заголовка нет —
 * ответ {@code 401} без тела, и дальше запрос не идёт.
 */
public final class DeskPass implements Filter {

    /** Заголовок с номером стойки, {@code "A14"}. */
    public static final String DESK = "X-Desk";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String desk = ((HttpServletRequest) request).getHeader(DESK);
        if (desk == null || desk.isBlank()) {
            ((HttpServletResponse) response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
