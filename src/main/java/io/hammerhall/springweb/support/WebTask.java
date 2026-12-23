package io.hammerhall.springweb.support;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.mock.web.MockServletContext;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.util.UrlPathHelper;

/**
 * Помощник закрытых тестов веб-кузни: поднимает Spring MVC из вложенных классов задачи
 * ({@code @RestController}, {@code @RestControllerAdvice}, {@code @Configuration}, {@code @Component})
 * и бинов ядра, которые кладёт проверка. Ответы — через {@link MockMvcTester}, без сервера и сети.
 *
 * <p><b>Изоляция (15.12, по замеру шага ноль).</b> Код ученика не должен видеть загрузчик секретов проверяющего
 * сервиса через загрузчик потока. Поэтому старт и закрытие контекста идут с загрузчиком потока = загрузчик решения,
 * и КАЖДЫЙ запрос {@link MockMvcTester} проходит через фильтр, который ставит его на время запроса — в том числе
 * запросы из других потоков теста. Бины ядра — готовые синглтоны (не поставщики), окружение через
 * {@code registerBean(…, () -> …)} не кладётся. Остальное время теста закрывает {@link SolutionLoader}:
 * каждый закрытый тест — {@code @ImperativeAllowed @ExtendWith(SolutionLoader.class)}.
 */
public final class WebTask implements AutoCloseable {

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class Mvc {}

    /** Типы, в которые контейнер не превращает строки: файлы, потоки, адреса, ресурсы, классы. */
    private static final List<Class<?>> REJECTED_CONVERSIONS = List.of(
            java.io.InputStream.class, java.io.Reader.class, java.io.File.class, java.nio.file.Path.class,
            java.net.URL.class, java.net.URI.class, org.springframework.core.io.Resource.class,
            org.springframework.core.io.Resource[].class, org.xml.sax.InputSource.class, Class.class, Class[].class);

    /** Редактор-отказ: превращение строки в такой тип в задаче не нужно. */
    public static final class RejectingEditor extends java.beans.PropertyEditorSupport {
        @Override
        public void setAsText(String text) {
            throw new IllegalArgumentException("Превращение строки в этот тип в задачах веб-кузни закрыто: " + text);
        }
    }

    private final AnnotationConfigWebApplicationContext context;
    private final MockMvcTester mvc;

    private final ClassLoader solution;

    private WebTask(AnnotationConfigWebApplicationContext context, ClassLoader solution) {
        this.context = context;
        this.solution = solution;
        this.mvc = MockMvcTester.from(context, builder -> builder
                .addFilters(serverPaths()).addFilters(new SolutionLoaderFilter(solution)).build());
    }

    /**
     * Путь запроса — как у сервера, где {@code DispatcherServlet} стоит на «/»: {@code getServletPath()} — путь целиком,
     * {@code getPathInfo()} — {@code null}. {@code MockMvc} кладёт их наоборот, и верный фильтр с {@code getServletPath()}
     * в проверке не узнавал бы свои адреса.
     */
    public static Filter serverPaths() {
        return (request, response, chain) -> chain.doFilter(new HttpServletRequestWrapper((HttpServletRequest) request) {
            @Override
            public String getServletPath() {
                return UrlPathHelper.defaultInstance.getPathWithinApplication((HttpServletRequest) getRequest());
            }

            @Override
            public String getPathInfo() { return null; }
        }, response);
    }

    /** Загрузчик потока = загрузчик решения на время одного запроса. */
    private record SolutionLoaderFilter(ClassLoader solution) implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            thread.setContextClassLoader(solution);
            try {
                chain.doFilter(request, response);
            } finally {
                thread.setContextClassLoader(previous);
            }
        }
    }

    private static <T> T inLoader(ClassLoader loader, Supplier<T> action) {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            return action.get();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    /** Поднять MVC: все вложенные классы задачи со стереотипом Spring + бины ядра (по одному на объект). */
    public static WebTask start(Class<?> task, Object... coreBeans) {
        var ctx = new AnnotationConfigWebApplicationContext();
        ctx.setServletContext(new MockServletContext());
        ctx.setClassLoader(task.getClassLoader());
        ctx.register(Mvc.class);
        Arrays.stream(task.getDeclaredClasses())
                .filter(c -> AnnotatedElementUtils.hasAnnotation(c, Component.class))
                .forEach(ctx::register);
        ctx.addBeanFactoryPostProcessor(bf -> {
            // SpEL в аннотациях (@Value("#{…}")) вычисляет контейнер, мимо сканера: выключено (проба 15.12 читала
            // файл секретов). Сканер проверяющего сервиса режет такие аннотации и сам — это вторая стена.
            bf.setBeanExpressionResolver(null);
            // Строку в файл, поток, адрес или класс контейнер превращает сам (редакторы свойств): @Value("file:…") на
            // поле InputStream читал jar секретов в ревью 15.12. Такие превращения закрыты — сканер их тоже режет.
            for (Class<?> type : REJECTED_CONVERSIONS) {
                bf.registerCustomEditor(type, RejectingEditor.class);
            }
            for (int i = 0; i < coreBeans.length; i++) {
                bf.registerSingleton("core" + i + coreBeans[i].getClass().getSimpleName(), coreBeans[i]);
            }
        });
        ClassLoader solution = task.getClassLoader();
        inLoader(solution, () -> { ctx.refresh(); return null; });
        return new WebTask(ctx, solution);
    }

    public MockMvcTester mvc() { return mvc; }

    @Override public void close() { inLoader(solution, () -> { context.close(); return null; }); }
}
