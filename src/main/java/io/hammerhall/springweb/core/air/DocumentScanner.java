package io.hammerhall.springweb.core.air;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Сканер документов — фильтр HTTP-запросов: номер документа приходит в заголовке {@value #DOCUMENT}. Документ в порядке —
 * запрос идёт дальше. Документ в стоп-листе — {@code sendError(403)}, сканер на настройке — {@code sendError(503)}, сканер
 * сломан — {@link IllegalStateException}; дальше такой запрос не идёт.
 */
public final class DocumentScanner implements Filter {

    /** Заголовок с номером документа. */
    public static final String DOCUMENT = "X-Document";

    private enum State { WORKS, TUNING, BROKEN }

    private final Set<String> stopList = ConcurrentHashMap.newKeySet();
    private volatile State state = State.WORKS;

    /** Для проверки: документ в стоп-листе. */
    public DocumentScanner stop(String document) { stopList.add(document); return this; }

    /** Для проверки: сканер работает. */
    public DocumentScanner works() { state = State.WORKS; return this; }

    /** Для проверки: сканер на настройке. */
    public DocumentScanner tuning() { state = State.TUNING; return this; }

    /** Для проверки: сканер сломан. */
    public DocumentScanner broken() { state = State.BROKEN; return this; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String document = ((HttpServletRequest) request).getHeader(DOCUMENT);
        HttpServletResponse answer = (HttpServletResponse) response;
        if (state == State.BROKEN) {
            throw new IllegalStateException("сканер 3: нет связи с scan-3.avia.internal");
        }
        if (state == State.TUNING) {
            answer.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "сканер 3 на настройке");
            return;
        }
        if (document != null && stopList.contains(document)) {
            answer.sendError(HttpServletResponse.SC_FORBIDDEN, "стоп-лист 7: документ " + document);
            return;
        }
        chain.doFilter(request, response);
    }
}
