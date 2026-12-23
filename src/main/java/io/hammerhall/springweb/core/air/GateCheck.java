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
 * Досмотр — фильтр HTTP-запросов: пропуск сотрудника приходит в заголовке {@value #PASS}. Пропуск действует — запрос идёт
 * дальше; пропуска нет или он не действует — ответ {@code 401} без тела, и дальше запрос не идёт.
 */
public final class GateCheck implements Filter {

    /** Заголовок с пропуском сотрудника. */
    public static final String PASS = "X-Crew-Pass";

    private final Checkpoint checkpoint;

    public GateCheck(Checkpoint checkpoint) { this.checkpoint = checkpoint; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (checkpoint.valid(((HttpServletRequest) request).getHeader(PASS))) {
            chain.doFilter(request, response);
            return;
        }
        HttpServletResponse refused = (HttpServletResponse) response;
        refused.setHeader("WWW-Authenticate", "CrewPass");
        refused.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }
}
