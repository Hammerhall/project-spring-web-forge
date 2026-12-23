package io.hammerhall.springweb.core.auc;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Журнал запросов — фильтр: строка о приходе («пришёл: GET /halls/3»), запрос идёт дальше, строка об уходе («ушёл: 200»;
 * запрос упал — «ушёл: сбой»).
 */
public final class JournalFilter implements Filter {

    private final VisitJournal journal;

    public JournalFilter(VisitJournal journal) { this.journal = journal; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest visit = (HttpServletRequest) request;
        journal.write("пришёл: " + visit.getMethod() + " " + visit.getRequestURI());
        String outcome = "сбой";
        try {
            chain.doFilter(request, response);
            outcome = String.valueOf(((HttpServletResponse) response).getStatus());
        } finally {
            journal.write("ушёл: " + outcome);
        }
    }
}
