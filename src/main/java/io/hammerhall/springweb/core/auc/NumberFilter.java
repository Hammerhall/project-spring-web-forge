package io.hammerhall.springweb.core.auc;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Номер обращения — фильтр HTTP-запросов: открывает обращение в журнале, кладёт его номер в заголовок ответа
 * {@value #HEADER} и пускает запрос дальше. Ответ готов или запрос упал — обращение закрыто.
 */
public final class NumberFilter implements Filter {

    /** Заголовок ответа с номером обращения. */
    public static final String HEADER = "X-Visit";

    private final VisitJournal journal;

    public NumberFilter(VisitJournal journal) { this.journal = journal; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String number = journal.open();
        try {
            ((HttpServletResponse) response).setHeader(HEADER, number);
            chain.doFilter(request, response);
        } finally {
            journal.close();
        }
    }
}
