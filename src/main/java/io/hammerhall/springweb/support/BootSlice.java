package io.hammerhall.springweb.support;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.AnnotatedGenericBeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.test.autoconfigure.TestSliceTestContextBootstrapper;
import org.springframework.boot.test.context.SpringBootContextLoader;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.AnnotationBeanNameGenerator;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.ClassMetadata;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.test.annotation.DirtiesContext.HierarchyMode;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextLoader;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.test.context.TestContextManager;
import org.springframework.test.context.cache.DefaultCacheAwareContextLoaderDelegate;
import org.springframework.test.context.cache.DefaultContextCache;
import org.springframework.test.context.support.DefaultBootstrapContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.context.web.WebMergedContextConfiguration;

/**
 * Задача на тест среза: ученик пишет класс с {@code @WebMvcTest}, проверка гоняет его на приложении — верном и сломанных.
 *
 * <pre>{@code
 * BootSlice.Result result = BootSlice.of(StoMind0101.OrderPageTest.class)
 *         .component(StoMind0101.OrderPage.class, StoMind0101.PriceDesk.class)
 *         .run();
 * }</pre>
 *
 * <p>Срез — настоящий, Boot: какие классы приложения попадут в контекст, решают аннотации ученика. {@code component} —
 * классы приложения, как если бы их нашло сканирование: контроллер, служба, обработчик ошибок. JUnit решению не виден,
 * поэтому тест — каждый открытый метод без параметров; поля с {@code @Autowired}, {@code @TestBean} заполняются, как всегда.
 * Изоляция — та же, что у {@link BootTask}.
 */
public final class BootSlice {

    private final Class<?> test;
    private final Set<Class<?>> components = new LinkedHashSet<>();
    private final Map<String, Object> beans = new LinkedHashMap<>();

    private BootSlice(Class<?> test) { this.test = test; }

    public static BootSlice of(Class<?> test) { return new BootSlice(test); }

    /** Классы приложения — их увидит сканирование среза. */
    public BootSlice component(Class<?>... types) {
        components.addAll(List.of(types));
        return this;
    }

    /** Объекты проверки, которые есть в приложении всегда, — например, поломка стенда. */
    public BootSlice with(Object... beans) {
        for (Object bean : beans) {
            this.beans.put("core" + this.beans.size() + bean.getClass().getSimpleName(), bean);
        }
        return this;
    }

    /**
     * Чем кончился прогон.
     *
     * @param failures метод → ошибка, только упавшие
     * @param tests    сколько методов-тестов в классе
     * @param context  контекст не поднялся — почему; {@code null} — поднялся
     */
    public record Result(Map<String, Throwable> failures, int tests, Throwable context) {
        public boolean passed() { return context == null && tests > 0 && failures.isEmpty(); }

        /** Одной строкой — для сообщения проверки. */
        public String summary() {
            if (context != null) {
                Throwable root = BootTask.root(context);
                return "контекст теста не поднялся: " + root.getClass().getSimpleName() + " — "
                        + SettingsGuard.firstLines(root.getMessage(), 4);
            }
            if (tests == 0) {
                return "в классе теста нет ни одного открытого метода без параметров";
            }
            return failures.isEmpty() ? "все методы прошли" : failures.entrySet().stream()
                    .map(e -> e.getKey() + ": " + SettingsGuard.firstLines(String.valueOf(e.getValue().getMessage()), 6))
                    .reduce((a, b) -> a + "\n" + b).orElseThrow();
        }
    }

    /** Поднять срез и прогнать все методы-тесты; контекст — свой у каждого прогона. */
    public Result run() {
        if (!AnnotatedElementUtils.hasAnnotation(test, WebMvcTest.class)) {
            throw new AssertionError("Над классом " + test.getSimpleName() + " нет @WebMvcTest.");
        }
        BootTask.refuseScanningTest(test);
        for (Class<?> type : components) {
            BootTask.refuseScanning(type);
        }
        ProjectFiles project = ProjectFiles.of(test.getNestHost());
        ProjectFiles.Resources resources = project.resources(test.getClassLoader());
        BootTask.Plan plan = new BootTask.Plan(List.copyOf(components), List.of(), List.of(), Map.copyOf(beans), false);
        return BootTask.inLoader(resources.getClassLoader(), () -> run(resources, plan));
    }

    private Result run(ProjectFiles.Resources resources, BootTask.Plan plan) {
        List<Method> methods = Arrays.stream(test.getMethods())
                .filter(m -> m.getDeclaringClass() == test && m.getParameterCount() == 0 && !Modifier.isStatic(m.getModifiers())
                        && m.getReturnType() == void.class)
                .sorted(Comparator.comparing(Method::getName)).toList();
        Map<String, Throwable> failures = new LinkedHashMap<>();
        TestContextManager manager = manager(resources, plan);
        try {
            manager.beforeTestClass();
            for (Method method : methods) {
                Object instance = instance();
                try {
                    manager.prepareTestInstance(instance);
                } catch (Exception | LinkageError e) {
                    AssertionError refusal = refusalIn(e);
                    if (refusal != null) {
                        throw refusal;
                    }
                    return new Result(Map.of(), methods.size(), e);
                }
                Throwable thrown = null;
                manager.beforeTestMethod(instance, method);
                try {
                    method.setAccessible(true);
                    method.invoke(instance);
                } catch (InvocationTargetException e) {
                    thrown = e.getCause();
                    failures.put(method.getName(), thrown);
                }
                manager.afterTestMethod(instance, method, thrown);
            }
            manager.afterTestClass();
            return new Result(failures, methods.size(), null);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            if (manager.getTestContext().hasApplicationContext()) {
                manager.getTestContext().markApplicationContextDirty(HierarchyMode.EXHAUSTIVE);
            }
        }
    }

    private static AssertionError refusalIn(Throwable e) {
        for (Throwable t = e; t != null && t != t.getCause(); t = t.getCause()) {
            if (t instanceof AssertionError refusal) {
                return refusal;
            }
        }
        return null;
    }

    private Object instance() {
        try {
            Constructor<?> constructor = test.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Класс " + test.getSimpleName() + " не создать: нужен конструктор без параметров.", e);
        }
    }

    private TestContextManager manager(ProjectFiles.Resources resources, BootTask.Plan plan) {
        Bootstrapper bootstrapper = new Bootstrapper(resources, plan);
        bootstrapper.setBootstrapContext(new DefaultBootstrapContext(test,
                new DefaultCacheAwareContextLoaderDelegate(new DefaultContextCache())));
        return new TestContextManager(bootstrapper);
    }

    // ------------------------------------------------------------------ срез Boot с приложением проверки

    /** Как у {@code @WebMvcTest}, но приложение не ищется по пакетам: его даёт проверка. */
    private static final class Bootstrapper extends TestSliceTestContextBootstrapper<WebMvcTest> {
        private final ProjectFiles.Resources resources;
        private final BootTask.Plan plan;

        Bootstrapper(ProjectFiles.Resources resources, BootTask.Plan plan) {
            this.resources = resources;
            this.plan = plan;
        }

        @Override
        protected Class<?>[] getOrFindConfigurationClasses(MergedContextConfiguration config) {
            return new Class<?>[] {SliceApp.class};
        }

        @Override
        protected MergedContextConfiguration processMergedContextConfiguration(MergedContextConfiguration config) {
            return new WebMergedContextConfiguration(super.processMergedContextConfiguration(config), "");
        }

        @Override
        protected ContextLoader resolveContextLoader(Class<?> testClass, List<ContextConfigurationAttributes> attributes) {
            return new Loader(resources, plan);
        }
    }

    private static final class Loader extends SpringBootContextLoader {
        private final ProjectFiles.Resources resources;
        private final BootTask.Plan plan;

        Loader(ProjectFiles.Resources resources, BootTask.Plan plan) {
            this.resources = resources;
            this.plan = plan;
        }

        @Override
        protected SpringApplication getSpringApplication() {
            // Классы приложения сканирует SliceComponents — через фильтр среза, поэтому источниками их не даём.
            return BootTask.application(resources, getEnvironment(), new BootTask.Plan(List.of(), List.of(), List.of(),
                    withComponents(), false), SliceApp.class);
        }

        private Map<String, Object> withComponents() {
            Map<String, Object> all = new LinkedHashMap<>(plan.beans());
            all.put(COMPONENTS, new Components(plan.sources()));
            return all;
        }

        @Override protected ConfigurableEnvironment getEnvironment() { return new BootTask.Environment(); }

        /** Свойства из {@code @WebMvcTest(properties = …)} — тоже текст решения. */
        @Override
        protected String[] getInlinedProperties(MergedContextConfiguration config) {
            String[] own = super.getInlinedProperties(config);
            TestPropertySourceUtils.convertInlinedPropertiesToMap(own).forEach((name, value) -> {
                SettingsGuard.checkName("@WebMvcTest(properties = …)", name);
                SettingsGuard.checkValue("@WebMvcTest(properties = …)", name, value);
            });
            List<String> all = new ArrayList<>(List.of(own));
            all.add("spring.config.location=optional:classpath:/");
            all.add("spring.test.mockmvc.print=none");   // срез не печатает запрос в System.out (иначе вывод мешает разбору вердикта)
            return all.toArray(String[]::new);
        }
    }

    private static final String COMPONENTS = "bootSliceComponents";

    private record Components(List<Class<?>> types) {}

    @SpringBootConfiguration(proxyBeanMethods = false)
    @Import(SliceComponents.class)
    static class SliceApp {}

    /** Сканирование приложения: каждый класс проходит через фильтр среза, как у {@code @SpringBootApplication}. */
    static final class SliceComponents implements ImportBeanDefinitionRegistrar {
        @Override
        public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            ConfigurableListableBeanFactory beans = (ConfigurableListableBeanFactory) registry;
            TypeExcludeFilter filter = new TypeExcludeFilter();
            filter.setBeanFactory(beans);
            for (Class<?> type : beans.getBean(COMPONENTS, Components.class).types()) {
                try {
                    if (filter.match(new Reflected(type), new ByReflection(type.getClassLoader()))) {
                        continue;
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                AnnotatedGenericBeanDefinition definition = new AnnotatedGenericBeanDefinition(type);
                registry.registerBeanDefinition(AnnotationBeanNameGenerator.INSTANCE.generateBeanName(definition, registry), definition);
            }
        }
    }

    private record ByReflection(ClassLoader loader) implements MetadataReaderFactory {
        @Override
        public MetadataReader getMetadataReader(String className) throws IOException {
            try {
                return new Reflected(Class.forName(className, false, loader));
            } catch (ClassNotFoundException e) {
                throw new IOException(e);
            }
        }

        @Override public MetadataReader getMetadataReader(Resource resource) { throw new UnsupportedOperationException(); }
        @Override public ResourceLoader getResourceLoader() { return new DefaultResourceLoader(loader); }
    }

    /** Метаданные класса — отражением, а не чтением байтов: у классов стенда файлов нет. */
    private record Reflected(Class<?> type) implements MetadataReader {
        @Override public Resource getResource() { throw new UnsupportedOperationException(); }
        @Override public ClassMetadata getClassMetadata() { return getAnnotationMetadata(); }
        @Override public AnnotationMetadata getAnnotationMetadata() { return AnnotationMetadata.introspect(type); }
    }
}
