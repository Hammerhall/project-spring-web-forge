package io.hammerhall.springweb.support;

import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.Servlet;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.ServletResponseWrapper;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.web.servlet.AbstractFilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.boot.web.servlet.ServletContextInitializerBeans;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * То, что вокруг приложения делает сервер, а {@code MockMvc} — нет. Стоит первым, раньше всех фильтров приложения:
 *
 * <ul>
 *   <li>загрузчик потока на время запроса — загрузчик приложения (изоляция, как у {@link WebTask});</li>
 *   <li><b>страница ошибок</b>: исключение, вышедшее из приложения, и {@code sendError} уходят вторым проходом на
 *       {@code /error}, как в Tomcat; клиент видит тело {@code BasicErrorController}, а не исключение;</li>
 *   <li><b>внутренний переход</b>: {@code forward:/index.html} и welcome page доходят до ответа — сервер ведёт переход
 *       вторым проходом через приложение, а {@code MockMvc} только записывает его адрес. На переходе стоят фильтры, которые
 *       Boot подключил и к нему, а кончился переход — ответ закрыт: дописать его фильтр снаружи уже не может;</li>
 *   <li><b>корректная остановка</b>: приложение останавливают — новые запросы не принимаются ({@code 503}), начатых ждут до
 *       {@code spring.lifecycle.timeout-per-shutdown-phase}; при {@code server.shutdown=immediate} не ждут.</li>
 * </ul>
 */
final class Traffic implements SmartLifecycle {

    private static final String TICKET = Traffic.class.getName() + ".ticket";

    private final Object lock = new Object();
    private Environment environment;
    private int active;
    private boolean running;
    private boolean refusing;
    private Runnable whenQuiet;

    void attach(Environment environment) { this.environment = environment; }

    // ------------------------------------------------------------------ остановка

    @Override public int getPhase() { return WebServerApplicationContext.GRACEFUL_SHUTDOWN_PHASE; }

    @Override public boolean isPauseable() { return false; }

    @Override
    public void start() {
        synchronized (lock) { running = true; }
    }

    @Override public void stop() { stop(() -> {}); }

    @Override
    public void stop(Runnable callback) {
        boolean immediate = "immediate".equalsIgnoreCase(environment.getProperty("server.shutdown"));
        boolean quiet;
        synchronized (lock) {
            running = false;
            refusing = true;
            quiet = immediate || active == 0;
            whenQuiet = quiet ? null : callback;
            lock.notifyAll();
        }
        if (quiet) {
            callback.run();
        }
    }

    @Override
    public boolean isRunning() {
        synchronized (lock) { return running; }
    }

    void awaitRefusing(Pending<?> stop) {
        synchronized (lock) {
            long until = System.nanoTime() + 5_000_000_000L;
            while (!refusing && !stop.finished()) {
                long left = (until - System.nanoTime()) / 1_000_000;
                if (left <= 0) {
                    throw new AssertionError("Остановка не дошла до приёма запросов за 5 с");
                }
                try {
                    lock.wait(Math.min(left, 50));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Проверку прервали");
                }
            }
        }
    }

    private boolean enter() {
        synchronized (lock) {
            if (refusing) {
                return false;
            }
            active++;
            return true;
        }
    }

    private void leave(AtomicBoolean ticket) {
        if (ticket == null || !ticket.compareAndSet(false, true)) {
            return;
        }
        Runnable callback = null;
        synchronized (lock) {
            if (--active == 0) {
                callback = whenQuiet;
                whenQuiet = null;
            }
        }
        if (callback != null) {
            callback.run();
        }
    }

    // ------------------------------------------------------------------ запрос

    Filter asFilter(ClassLoader loader, Supplier<? extends Servlet> dispatcher, String errorPath) {
        return (request, response, chain) -> {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            thread.setContextClassLoader(loader);
            try {
                serve((HttpServletRequest) request, (HttpServletResponse) response, chain, dispatcher, errorPath);
            } finally {
                thread.setContextClassLoader(previous);
            }
        };
    }

    private void serve(HttpServletRequest request, HttpServletResponse response, FilterChain chain,
            Supplier<? extends Servlet> dispatcher, String errorPath) throws IOException, ServletException {
        if (request.getAttribute(TICKET) == null) {
            if (!enter()) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.setHeader("Connection", "close");
                return;
            }
            request.setAttribute(TICKET, new AtomicBoolean());
        }
        AtomicBoolean ticket = (AtomicBoolean) request.getAttribute(TICKET);
        boolean later = false;
        try {
            withErrorPage(request, response, chain, dispatcher, errorPath);
            if (request.isAsyncStarted()) {
                later = true;
                request.getAsyncContext().addListener(new WhenDone(() -> leave(ticket)));
            }
        } finally {
            if (!later) {
                leave(ticket);
            }
        }
    }

    private static void withErrorPage(HttpServletRequest request, HttpServletResponse response, FilterChain chain,
            Supplier<? extends Servlet> dispatcher, String errorPath) throws IOException, ServletException {
        SendError sent = new SendError(response);
        Throwable failure = null;
        try {
            chain.doFilter(new Forwarding(request, dispatcher), sent);
        } catch (IOException | ServletException | RuntimeException | Error e) {
            failure = e;
        }
        if (failure == null && sent.status == 0) {
            return;
        }
        if (failure instanceof AssertionError || response.isCommitted()) {      // отказ помощника — не ответ приложения
            rethrow(failure);
            return;
        }
        Throwable cause = failure instanceof ServletException wrapped && wrapped.getRootCause() != null
                ? wrapped.getRootCause() : failure;
        int status = failure != null ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR : sent.status;
        response.resetBuffer();
        response.setStatus(status);
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, status);
        request.setAttribute(RequestDispatcher.ERROR_MESSAGE, failure == null ? sent.message
                : cause.getMessage() == null ? "" : cause.getMessage());
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, request.getRequestURI());
        request.setAttribute(RequestDispatcher.ERROR_SERVLET_NAME, "dispatcherServlet");
        if (cause != null) {
            request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, cause);
            request.setAttribute(RequestDispatcher.ERROR_EXCEPTION_TYPE, cause.getClass());
        }
        SendError again = new SendError(response);
        dispatcher.get().service(new ErrorDispatch(request, errorPath), again);
        if (again.status != 0) {                                                // страницы ошибок нет — ответ сервера как есть
            rethrow(failure);
            response.sendError(status, sent.message);
        }
    }

    private static void rethrow(Throwable failure) throws IOException, ServletException {
        switch (failure) {
            case null -> {}
            case IOException e -> throw e;
            case ServletException e -> throw e;
            case RuntimeException e -> throw e;
            case Error e -> throw e;
            default -> throw new ServletException(failure);
        }
    }

    /** {@code sendError} — не ответ, а просьба к серверу показать страницу ошибок. */
    private static final class SendError extends HttpServletResponseWrapper {
        private int status;
        private String message = "";
        private boolean finished;

        SendError(HttpServletResponse response) { super(response); }

        @Override public void sendError(int status) { sendError(status, ""); }

        @Override
        public void sendError(int status, String message) {
            if (isCommitted()) {
                throw new IllegalStateException("Ответ уже отправлен");
            }
            this.status = status;
            this.message = message == null ? "" : message;
        }

        @Override public boolean isCommitted() { return finished || status != 0 || super.isCommitted(); }

        @Override
        public ServletOutputStream getOutputStream() throws IOException {
            return finished ? new Nowhere() : super.getOutputStream();
        }

        @Override
        public PrintWriter getWriter() throws IOException {
            return finished ? new PrintWriter(Writer.nullWriter()) : super.getWriter();
        }

        @Override public int getStatus() { return status != 0 ? status : super.getStatus(); }
    }

    /** Закрытый ответ: что в него допишут, никуда не уйдёт. */
    private static final class Nowhere extends ServletOutputStream {
        @Override public boolean isReady() { return true; }
        @Override public void setWriteListener(WriteListener listener) {}
        @Override public void write(int b) {}
    }

    /** Запрос, у которого внутренний переход ведёт в приложение, а не в запись {@code forwardedUrl}. */
    private static final class Forwarding extends HttpServletRequestWrapper {
        private final Supplier<? extends Servlet> dispatcher;

        Forwarding(HttpServletRequest request, Supplier<? extends Servlet> dispatcher) {
            super(request);
            this.dispatcher = dispatcher;
        }

        @Override
        public RequestDispatcher getRequestDispatcher(String path) {
            RequestDispatcher recorded = super.getRequestDispatcher(path);
            return new RequestDispatcher() {
                @Override
                public void forward(ServletRequest request, ServletResponse response) throws ServletException, IOException {
                    HttpServletRequest from = (HttpServletRequest) request;
                    String clean = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
                    String uri = from.getRequestURI();
                    String target = clean.startsWith("/") ? clean : uri.substring(0, uri.lastIndexOf('/') + 1) + clean;
                    if (target.equals(uri)) {
                        throw new ServletException("Внутренний переход с " + uri + " ведёт на тот же адрес");
                    }
                    response.resetBuffer();
                    Servlet servlet = dispatcher.get();
                    new Passage(onForward(servlet, target), servlet).doFilter(new ForwardDispatch(from, target), response);
                    finish(response);
                }

                @Override
                public void include(ServletRequest request, ServletResponse response) throws ServletException, IOException {
                    recorded.include(request, response);
                }
            };
        }
    }

    /** Фильтры, которые Boot ставит и на внутренний переход: по умолчанию это каждый {@code OncePerRequestFilter}. */
    private static Iterator<Filter> onForward(Servlet servlet, String target) {
        List<Filter> found = new ArrayList<>();
        for (ServletContextInitializer bean : new ServletContextInitializerBeans(
                ((DispatcherServlet) servlet).getWebApplicationContext())) {
            if (bean instanceof AbstractFilterRegistrationBean<?> filter && filter.isEnabled()
                    && filter.determineDispatcherTypes().contains(DispatcherType.FORWARD)
                    && (filter.getUrlPatterns().isEmpty()
                            || filter.getUrlPatterns().stream().anyMatch(pattern -> matches(pattern, target)))) {
                found.add(filter.getFilter());
            }
        }
        return found.iterator();
    }

    private static boolean matches(String pattern, String path) {
        return pattern.equals("/*") || pattern.equals(path)
                || pattern.endsWith("/*") && (path + "/").startsWith(pattern.substring(0, pattern.length() - 1))
                || pattern.startsWith("*.") && path.endsWith(pattern.substring(1));
    }

    private record Passage(Iterator<Filter> filters, Servlet servlet) implements FilterChain {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response) throws IOException, ServletException {
            if (filters.hasNext()) {
                filters.next().doFilter(request, response, this);
            } else {
                servlet.service(request, response);
            }
        }
    }

    /** Переход кончился — ответ закрыт, даже обёрнутый фильтром: у Tomcat 11 это suspendWrappedResponseAfterForward. */
    private static void finish(ServletResponse response) {
        ServletResponse inner = response;
        while (!(inner instanceof SendError) && inner instanceof ServletResponseWrapper wrapper) {
            inner = wrapper.getResponse();
        }
        if (inner instanceof SendError sent) {
            sent.finished = true;
        }
    }

    /** Второй проход внутреннего перехода: тот же запрос по другому адресу. */
    private static final class ForwardDispatch extends HttpServletRequestWrapper {
        private final String path;

        ForwardDispatch(HttpServletRequest request, String path) {
            super(request);
            this.path = path;
        }

        @Override public String getRequestURI() { return getContextPath() + path; }
        @Override public StringBuffer getRequestURL() { return new StringBuffer(getRequestURI()); }
        @Override public String getServletPath() { return path; }
        @Override public String getPathInfo() { return null; }
        @Override public DispatcherType getDispatcherType() { return DispatcherType.FORWARD; }
    }

    /** Второй проход: тот же запрос по адресу страницы ошибок. */
    private static final class ErrorDispatch extends HttpServletRequestWrapper {
        private final String path;

        ErrorDispatch(HttpServletRequest request, String path) {
            super(request);
            this.path = path;
        }

        @Override public String getRequestURI() { return getContextPath() + path; }
        @Override public StringBuffer getRequestURL() { return new StringBuffer(getRequestURI()); }
        @Override public String getServletPath() { return ""; }
        @Override public String getPathInfo() { return path; }
        @Override public DispatcherType getDispatcherType() { return DispatcherType.ERROR; }
    }

    private record WhenDone(Runnable action) implements AsyncListener {
        @Override public void onComplete(AsyncEvent event) { action.run(); }
        @Override public void onTimeout(AsyncEvent event) {}
        @Override public void onError(AsyncEvent event) {}
        @Override public void onStartAsync(AsyncEvent event) {}
    }
}
