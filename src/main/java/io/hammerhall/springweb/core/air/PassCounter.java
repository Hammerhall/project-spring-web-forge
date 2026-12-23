package io.hammerhall.springweb.core.air;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

/** Счётчик прохода — фильтр HTTP-запросов: отмечает каждый запрос, который до него дошёл, и пускает его дальше. */
public final class PassCounter implements Filter {

    private final Checkpoint checkpoint;

    public PassCounter(Checkpoint checkpoint) { this.checkpoint = checkpoint; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        checkpoint.count(http.getMethod() + " " + http.getRequestURI());
        chain.doFilter(request, response);
    }
}
