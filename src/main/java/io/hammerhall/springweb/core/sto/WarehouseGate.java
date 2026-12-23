package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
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
 * Турникет — фильтр HTTP-запросов со счётчиком. Пропуск кладовщика приходит в заголовке {@value #PASS}. Пропуск выдан —
 * турникет считает проход и пускает запрос дальше; пропуска нет или он чужой — турникет считает отказ и отвечает
 * {@code 403} без тела.
 */
public final class WarehouseGate implements Filter {

    /** Заголовок с пропуском кладовщика. */
    public static final String PASS = "X-Warehouse-Pass";

    /** Выданные пропуска. */
    public static final class Passes {
        private final Set<String> issued = ConcurrentHashMap.newKeySet();
        private final CallLog log;

        public Passes(CallLog log) { this.log = log; }

        /** Для проверки: выдать пропуск. */
        public Passes issue(String pass) { issued.add(pass); return this; }

        /** Выдан ли такой пропуск; {@code null} — пропуска нет. Журнал: {@code warehouse-pass <пропуск>}. */
        public boolean issued(String pass) {
            log.add("warehouse-pass " + pass);
            return pass != null && issued.contains(pass);
        }
    }

    /**
     * Счёт турникета с начала смены.
     *
     * @param passed  сколько запросов прошло
     * @param refused скольким отказано
     */
    public record Tally(int passed, int refused) {}

    private final Passes passes;
    private Tally tally = new Tally(0, 0);

    public WarehouseGate(Passes passes) { this.passes = passes; }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        boolean mayEnter = passes.issued(((HttpServletRequest) request).getHeader(PASS));
        count(mayEnter);
        if (mayEnter) {
            chain.doFilter(request, response);
        } else {
            ((HttpServletResponse) response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    private synchronized void count(boolean mayEnter) {
        tally = mayEnter ? new Tally(tally.passed() + 1, tally.refused()) : new Tally(tally.passed(), tally.refused() + 1);
    }

    /** Сколько этот турникет насчитал. */
    public synchronized Tally tally() { return tally; }
}
