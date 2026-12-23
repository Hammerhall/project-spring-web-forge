package io.hammerhall.springweb.support;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationImportSelector;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.ServerHttpMessageConvertersCustomizer;
import org.springframework.boot.web.context.servlet.AnnotationConfigServletWebApplicationContext;
import org.springframework.boot.web.context.servlet.ApplicationServletEnvironment;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.SpringBootMockMvcBuilderCustomizer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.AnnotationAttributes;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.DescriptiveResource;
import org.springframework.core.io.Resource;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.mock.web.MockServletContext;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.ConfigurableWebApplicationContext;

/**
 * Помощник закрытых тестов: веб-приложение Spring Boot из вложенных классов задачи — без порта, без сети и без диска.
 *
 * <pre>{@code
 * try (var app = BootTask.of(StoCode0101.class).with(prices, clock).profiles("prod").start()) {
 *     assertThat(app.mvc().get().uri("/prices/17")).hasStatus(200);
 * }
 * }</pre>
 *
 * <p>Запускает настоящий {@link SpringApplication}: окружение, профили, {@code application.yml}, события запуска,
 * проверка настроек — как у приложения. Настройки решение пишет строкой с {@link ResourceFile}. Автоконфигурации —
 * явный список {@link Kit}: только нужное вебу. Ошибка ответа проходит через страницу ошибок, как в сервере.
 *
 * <p><b>Изоляция</b> — та же, что у {@link WebTask}: старт, остановка и каждый запрос идут с загрузчиком приложения, а не
 * закрытых тестов; SpEL выключен; строку в файл, поток или класс Spring не превращает. Сверх того: настройки проходят
 * {@link SettingsGuard}, ресурс по адресу не открывается, переменных среды и свойств машины приложение не видит.
 */
public final class BootTask implements AutoCloseable {

    // ------------------------------------------------------------------ как собрать

    /** Начать сборку: класс задачи (или стенда), вложенные классы которого — приложение. */
    public static Builder of(Class<?> task) {
        return new Builder(task);
    }

    /** Наборы автоконфигураций. {@link #WEB} есть всегда. */
    public enum Kit {
        /** Spring MVC, JSON, проверка входа, страница ошибок, сообщения, фоновый исполнитель. */
        WEB(
                "org.springframework.boot.autoconfigure.aop.AopAutoConfiguration",
                "org.springframework.boot.autoconfigure.availability.ApplicationAvailabilityAutoConfiguration",
                "org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration",
                // за прокси: ForwardedHeaderFilter ставит сам Boot — по server.request.header.forwarded.strategy=framework
                // (в 4.2 — новое имя) или по прежнему server.forward-headers-strategy; приставку пути — только с use-prefix.
                // Режим native делает сервер (Tomcat), которого в проверке нет.
                "org.springframework.boot.web.server.autoconfigure.servlet.ServletWebServerConfiguration",
                "org.springframework.boot.autoconfigure.context.LifecycleAutoConfiguration",
                "org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration",
                "org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration",
                "org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration",
                "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
                "org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration",
                "org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration",
                "org.springframework.boot.servlet.autoconfigure.HttpEncodingAutoConfiguration",
                "org.springframework.boot.servlet.autoconfigure.MultipartAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration"),
        /** Клиенты чужих сервисов: {@code RestClient.Builder}, группы {@code @HttpExchange}. Сеть — {@link Partner}. */
        CLIENTS(
                "org.springframework.boot.http.client.autoconfigure.HttpClientAutoConfiguration",
                "org.springframework.boot.http.client.autoconfigure.imperative.ImperativeHttpClientAutoConfiguration",
                "org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration",
                "org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration",
                "org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration"),
        /** Actuator по HTTP. Настоящих дампов памяти и потоков нет — вместо них {@link StandInEndpoints}. */
        ACTUATOR(
                "org.springframework.boot.actuate.autoconfigure.beans.BeansEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.condition.ConditionsReportEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.context.properties.ConfigurationPropertiesReportEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.endpoint.jackson.JacksonEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.env.EnvironmentEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.info.InfoContributorAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.info.InfoEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.web.exchanges.HttpExchangesEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.web.mappings.MappingsEndpointAutoConfiguration",
                "org.springframework.boot.actuate.autoconfigure.web.server.ManagementContextAutoConfiguration",
                "org.springframework.boot.servlet.autoconfigure.actuate.web.ServletManagementContextAutoConfiguration",
                "org.springframework.boot.servlet.autoconfigure.actuate.web.exchanges.ServletHttpExchangesAutoConfiguration",
                "org.springframework.boot.servlet.autoconfigure.actuate.web.mappings.ServletMappingsAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.actuate.endpoint.web.WebMvcHealthEndpointExtensionAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.actuate.web.mappings.WebMvcMappingsAutoConfiguration",
                "org.springframework.boot.health.autoconfigure.actuate.endpoint.AvailabilityProbesAutoConfiguration",
                "org.springframework.boot.health.autoconfigure.actuate.endpoint.HealthEndpointAutoConfiguration",
                "org.springframework.boot.health.autoconfigure.application.AvailabilityHealthContributorAutoConfiguration",
                "org.springframework.boot.health.autoconfigure.contributor.HealthContributorAutoConfiguration",
                "org.springframework.boot.health.autoconfigure.registry.HealthContributorRegistryAutoConfiguration"),
        /** Счётчики в памяти и наблюдения запросов. */
        METRICS(
                "org.springframework.boot.micrometer.metrics.autoconfigure.CompositeMeterRegistryAutoConfiguration",
                "org.springframework.boot.micrometer.metrics.autoconfigure.MetricsAutoConfiguration",
                "org.springframework.boot.micrometer.metrics.autoconfigure.MetricsEndpointAutoConfiguration",
                "org.springframework.boot.micrometer.metrics.autoconfigure.export.simple.SimpleMetricsExportAutoConfiguration",
                "org.springframework.boot.micrometer.observation.autoconfigure.ObservationAutoConfiguration",
                "org.springframework.boot.webmvc.autoconfigure.WebMvcObservationAutoConfiguration",
                "org.springframework.boot.restclient.autoconfigure.RestClientObservationAutoConfiguration");

        final List<String> names;

        Kit(String... names) { this.names = List.of(names); }
    }

    /** Сборка приложения. Порядок вызовов не важен; {@link #start()} — в конце. */
    public static final class Builder {

        private final Class<?> task;
        private final Set<Class<?>> components = new LinkedHashSet<>();
        private final Set<Class<?>> skipped = new LinkedHashSet<>();
        private boolean settingsScan = true;
        private final Map<String, Object> beans = new LinkedHashMap<>();
        private final Map<String, String> files = new LinkedHashMap<>();
        private final Map<String, Object> environment = new LinkedHashMap<>();
        private final List<String> arguments = new ArrayList<>();
        private final Set<Kit> kits = new LinkedHashSet<>(Set.of(Kit.WEB));
        private final List<String> autoConfigurations = new ArrayList<>();

        private Builder(Class<?> task) { this.task = task; }

        /** Бины проверки: службы ядра, часы, журнал — готовые объекты, по одному бину на объект. */
        public Builder with(Object... beans) {
            for (Object bean : beans) {
                named("core" + this.beans.size() + bean.getClass().getSimpleName(), bean);
            }
            return this;
        }

        /** Бин проверки под своим именем — когда имя что-то решает. */
        public Builder named(String name, Object bean) {
            if (beans.putIfAbsent(name, bean) != null) {
                throw new IllegalArgumentException("Бин " + name + " уже есть");
            }
            return this;
        }

        /** Часы приложения. */
        public Builder clock(Clock clock) { return named("clock", clock); }

        /** Включить профили: {@code --spring.profiles.active=…}. */
        public Builder profiles(String... profiles) {
            return property("spring.profiles.active", String.join(",", profiles));
        }

        /** Настройка от проверки — как аргумент запуска {@code --имя=значение}: сильнее всего, что написало решение. */
        public Builder property(String name, Object value) {
            arguments.add("--" + name + "=" + value);
            return this;
        }

        /** Переменная среды: сильнее файла, слабее аргумента запуска. Настоящих переменных приложение не видит. */
        public Builder env(String name, String value) {
            environment.put(name, value);
            return this;
        }

        /** Файл проекта от проверки — в дополнение к файлам решения. */
        public Builder file(String path, String text) {
            files.put(path, text);
            return this;
        }

        /** Класс приложения сверх вложенных: контроллер стенда, служба. */
        public Builder component(Class<?>... types) {
            components.addAll(List.of(types));
            return this;
        }

        /** Вложенный класс, который в этом прогоне не участвует. */
        public Builder without(Class<?>... types) {
            skipped.addAll(List.of(types));
            return this;
        }

        /** Добавить Actuator. */
        public Builder actuator() { return kit(Kit.ACTUATOR); }

        /**
         * Записи {@code @ConfigurationProperties} сами не подключаются — как в приложении без
         * {@code @ConfigurationPropertiesScan}. Для задач о стартере: забытый {@code @EnableConfigurationProperties}
         * у стартера иначе не виден.
         */
        public Builder withoutSettingsScan() {
            settingsScan = false;
            return this;
        }

        /** Добавить счётчики и наблюдения. */
        public Builder metrics() { return kit(Kit.METRICS); }

        /** Добавить клиентов чужих сервисов; все их запросы попадают к {@code partner}, в сеть не уходит ничего. */
        public Builder partner(Partner partner) {
            kit(Kit.CLIENTS);
            return named("clientHttpRequestFactoryBuilder", partner);
        }

        public Builder kit(Kit kit) {
            kits.add(kit);
            return this;
        }

        /** Автоконфигурация сверх наборов — по имени класса. */
        public Builder auto(String... classNames) {
            autoConfigurations.addAll(List.of(classNames));
            return this;
        }

        /** Запустить приложение. Не запустилось — {@link AssertionError} с причиной: её увидит ученик. */
        public BootTask start() {
            try {
                return run();
            } catch (StartFailure failure) {
                Throwable cause = failure.getCause();
                Throwable root = root(cause);
                throw new AssertionError("Приложение не запустилось: " + root.getClass().getSimpleName() + " — "
                        + SettingsGuard.firstLines(root.getMessage(), 8), cause);
            }
        }

        /** Приложение не должно запуститься: вернуть ошибку старта, {@code null} — запустилось. */
        public Throwable startFailure() {
            try (BootTask started = run()) {
                return null;
            } catch (StartFailure failure) {
                return failure.getCause();
            }
        }

        /** Ошибка самого приложения — в отличие от отказа помощника ({@link AssertionError}). */
        private static final class StartFailure extends RuntimeException {
            StartFailure(Throwable cause) { super(cause); }
        }

        private BootTask run() {
            ProjectFiles project = ProjectFiles.of(task);
            files.forEach(project::add);
            components.stream().filter(type -> task.getClassLoader().getResource(ClassOutline.path(type)) == null)
                    .forEach(project::stand);
            ProjectFiles.Resources resources = project.resources(task.getClassLoader());
            Plan plan = plan();
            return inLoader(resources.getClassLoader(), () -> launch(resources, plan));
        }

        private Plan plan() {
            Set<Class<?>> all = new LinkedHashSet<>(Arrays.asList(task.getDeclaredClasses()));
            all.addAll(components);
            all.removeAll(skipped);
            List<Class<?>> sources = new ArrayList<>();
            List<Class<?>> settings = new ArrayList<>();
            List<String> auto = new ArrayList<>();
            Set<Class<?>> enabled = new LinkedHashSet<>();
            for (Class<?> type : all) {
                refuseScanning(type);
                MergedAnnotations.from(type).stream(EnableConfigurationProperties.class)
                        .forEach(a -> enabled.addAll(List.of(a.getClassArray("value"))));
            }
            for (Class<?> type : all) {
                if (AnnotatedElementUtils.hasAnnotation(type, AutoConfiguration.class)) {
                    auto.add(type.getName());                    // стартер решения: после приложения, как в Boot
                } else if (AnnotatedElementUtils.hasAnnotation(type, Component.class)) {
                    sources.add(type);
                } else if (AnnotatedElementUtils.hasAnnotation(type, ConfigurationProperties.class)
                        && settingsScan && !enabled.contains(type)) {
                    settings.add(type);                          // как @ConfigurationPropertiesScan на классе приложения
                }
            }
            for (Class<?> type : settings) {
                SettingsGuard.checkSettingsType(type);
            }
            for (Class<?> type : enabled) {
                SettingsGuard.checkSettingsType(type);
            }
            kits.forEach(kit -> auto.addAll(kit.names));
            auto.addAll(autoConfigurations);
            return new Plan(List.copyOf(sources), List.copyOf(settings), List.copyOf(auto), Map.copyOf(beans),
                    kits.contains(Kit.ACTUATOR));
        }

        private BootTask launch(ProjectFiles.Resources resources, Plan plan) {
            Environment environment = new Environment();
            if (!this.environment.isEmpty()) {
                environment.getPropertySources().addLast(new SystemEnvironmentPropertySource(
                        StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, Map.copyOf(this.environment)));
            }
            SpringApplication application = application(resources, environment, plan, App.class);
            Traffic traffic = new Traffic();
            application.addInitializers((ConfigurableApplicationContext context) -> {
                traffic.attach(context.getEnvironment());
                context.getBeanFactory().registerSingleton("bootTaskTraffic", traffic);
            });
            List<String> arguments = new ArrayList<>(this.arguments);
            arguments.add("--spring.config.location=optional:classpath:/");       // настройки — только из файлов проекта, не с диска
            ConfigurableApplicationContext context;
            try {
                context = application.run(arguments.toArray(String[]::new));
            } catch (AssertionError refusal) {
                throw refusal;
            } catch (Throwable e) {
                AssertionError refusal = refusalIn(e);
                if (refusal != null) {
                    throw refusal;
                }
                throw new StartFailure(e);
            }
            return new BootTask((ConfigurableWebApplicationContext) context, traffic);
        }
    }

    // ------------------------------------------------------------------ запуск: общее с BootSlice

    /** Что проверка кладёт в приложение. Объекты — готовые синглтоны, не поставщики. */
    record Plan(List<Class<?>> sources, List<Class<?>> settings, List<String> autoConfigurations, Map<String, Object> beans,
                boolean actuator) {}

    /**
     * Есть ли у приложения файлы сообщений, Boot запоминает на всю JVM — по имени файла, а не по приложению. Тесты сборки
     * идут в одной JVM, и ответ прошлого приложения достался бы следующему: файлы есть, а текстов нет.
     */
    private static void forgetMessageFiles() {
        try {
            Class<?> condition = Class.forName("org.springframework.boot.autoconfigure.context."
                    + "MessageSourceAutoConfiguration$ResourceBundleCondition", true, SpringApplication.class.getClassLoader());
            var remembered = condition.getDeclaredField("cache");
            remembered.setAccessible(true);
            ((Map<?, ?>) remembered.get(null)).clear();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Память Boot о файлах сообщений не очистилась", e);
        }
    }

    /** {@link SpringApplication} с мерами изоляции: загрузчик и ресурсы приложения, окружение без машины, стены бинов. */
    static SpringApplication application(ProjectFiles.Resources resources, ConfigurableEnvironment environment, Plan plan,
            Class<?> app) {
        // Журнал не настраиваем: файлов и цветного вывода у проверки нет.
        System.setProperty("org.springframework.boot.logging.LoggingSystem", "none");
        forgetMessageFiles();
        Set<Class<?>> sources = new LinkedHashSet<>();
        sources.add(app);
        sources.addAll(plan.sources());
        SpringApplication application = new SpringApplication(resources, sources.toArray(Class<?>[]::new));
        application.setMainApplicationClass(app);
        application.setEnvironment(environment);
        application.setWebApplicationType(WebApplicationType.SERVLET);
        application.setBannerMode(Banner.Mode.OFF);
        application.setLogStartupInfo(false);
        application.setRegisterShutdownHook(false);
        application.setApplicationContextFactory(type -> new AnnotationConfigServletWebApplicationContext(new LockedBeanFactory()));
        application.addInitializers((ConfigurableApplicationContext context) -> {
            SettingsGuard.checkEnvironment(context.getEnvironment());
            if (context instanceof ConfigurableWebApplicationContext web && web.getServletContext() == null) {
                web.setServletContext(new MockServletContext(new NoWebFiles()));
            }
            isolate(context, plan);
        });
        return application;
    }

    /** Типы, в которые Spring не превращает строки, — список {@link WebTask}, кроме URI: адрес партнёра — обычная настройка. */
    private static final List<Class<?>> REJECTED_CONVERSIONS = List.of(
            java.io.InputStream.class, java.io.Reader.class, java.io.File.class, java.nio.file.Path.class, java.net.URL.class,
            Resource.class, Resource[].class, org.xml.sax.InputSource.class, Class.class, Class[].class);

    /** Стены бинов — до первого определения бина решения. */
    static void isolate(ConfigurableApplicationContext context, Plan plan) {
        ConfigurableListableBeanFactory beans = context.getBeanFactory();
        for (Class<?> type : REJECTED_CONVERSIONS) {
            beans.registerCustomEditor(type, WebTask.RejectingEditor.class);
        }
        beans.registerCustomEditor(java.net.URI.class, SiteAddressEditor.class);
        // Бины проверки — раньше автоконфигураций: условия «бина нет» обязаны их видеть.
        beans.registerSingleton(PLAN, plan);
        plan.beans().forEach(beans::registerSingleton);
        // SpEL выключается первым шагом старта: раньше контейнер включил бы его снова. Закрыто и выражение из настройки,
        // подставленной в @Value("${…}"), — его сканер не видит.
        context.addBeanFactoryPostProcessor(new NoExpressions());
    }

    /**
     * Фабрика бинов приложения с навсегда выключенным SpEL. Контейнер и {@code @Value} вычисляют {@code #{…}} этим
     * вычислителем; решение могло бы включить его обратно своим {@code BeanFactoryPostProcessor} и получить
     * исполнение выражения из строки — мимо сканера. Здесь любое включение гасится: вычислителя нет.
     */
    static final class LockedBeanFactory extends org.springframework.beans.factory.support.DefaultListableBeanFactory {
        @Override
        public void setBeanExpressionResolver(org.springframework.beans.factory.config.BeanExpressionResolver resolver) {
            super.setBeanExpressionResolver(null);
        }
    }

    private static final List<String> CLOSED_TYPES = List.of(
            "org.springframework.boot.actuate.autoconfigure.management.", "org.springframework.boot.actuate.management.",
            "org.springframework.boot.actuate.autoconfigure.logging.", "org.springframework.boot.actuate.logging.",
            "org.springframework.boot.actuate.autoconfigure.sbom.", "org.springframework.boot.actuate.sbom.",
            "org.springframework.boot.autoconfigure.ssl.", "org.springframework.boot.autoconfigure.admin.",
            "org.springframework.boot.autoconfigure.jmx.", "org.springframework.boot.tomcat.");

    private static final class NoExpressions implements BeanDefinitionRegistryPostProcessor {
        @Override
        public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
            ((ConfigurableListableBeanFactory) registry).setBeanExpressionResolver(null);
        }

        /** Когда все определения уже есть: @Import и ImportSelector решения могли назвать то, чего список проверки не даёт. */
        @Override
        public void postProcessBeanFactory(ConfigurableListableBeanFactory beans) {
            for (String name : beans.getBeanDefinitionNames()) {
                String type = beans.getBeanDefinition(name).getBeanClassName();
                if (type != null && CLOSED_TYPES.stream().anyMatch(type::startsWith)) {
                    throw new AssertionError("Автоконфигурация " + type.substring(type.lastIndexOf('.') + 1)
                            + " в проверке закрыта: она открывает файлы, память или порт.");
                }
            }
        }
    }

    static final String PLAN = "bootTaskPlan";

    /** URI из настройки — только адрес сайта или путь; {@code classpath:…} редактор Spring превратил бы в путь к jar. */
    public static final class SiteAddressEditor extends java.beans.PropertyEditorSupport {
        @Override
        public void setAsText(String text) {
            java.net.URI uri = java.net.URI.create(text.strip());
            if (uri.getScheme() != null && !Set.of("http", "https", "urn").contains(uri.getScheme().toLowerCase(java.util.Locale.ROOT))) {
                throw new IllegalArgumentException("Адрес с такой схемой в проверке закрыт: " + text);
            }
            setValue(uri);
        }
    }

    /** Окружение приложения без переменных среды и свойств машины. */
    static final class Environment extends ApplicationServletEnvironment {
        @Override
        protected void customizePropertySources(org.springframework.core.env.MutablePropertySources sources) {
            // ни systemProperties, ни systemEnvironment: решение видит только своё и то, что дала проверка
        }

        @Override public Map<String, Object> getSystemEnvironment() { return Map.of(); }
        @Override public Map<String, Object> getSystemProperties() { return Map.of(); }
    }

    /** Папки веб-приложения нет — как у запущенного jar. Иначе {@code GET /application.yml} отдал бы файл настроек. */
    private static final class NoWebFiles extends DefaultResourceLoader {
        @Override public Resource getResource(String location) { return new DescriptiveResource("нет файла " + location); }
    }

    /** Класс приложения: автоконфигурации по списку проверки и записи настроек решения. */
    @Configuration(proxyBeanMethods = false)
    @Import({AutoConfigurations.class, Settings.class, StandInEndpoints.class})
    static class App {}

    /** Выбор автоконфигураций Boot — настоящий (порядок, условия, {@code spring.autoconfigure.exclude}), список — проверки. */
    static final class AutoConfigurations extends AutoConfigurationImportSelector {
        @Override protected boolean isEnabled(AnnotationMetadata metadata) { return true; }

        @Override
        protected AnnotationAttributes getAttributes(AnnotationMetadata metadata) {
            AnnotationAttributes none = new AnnotationAttributes();
            none.put("exclude", new String[0]);
            none.put("excludeName", new String[0]);
            return none;
        }

        @Override
        protected List<String> getCandidateConfigurations(AnnotationMetadata metadata, AnnotationAttributes attributes) {
            return new ArrayList<>(getBeanFactory().getBean(PLAN, Plan.class).autoConfigurations());
        }
    }

    /** Записи {@code @ConfigurationProperties} решения — тем же кодом Boot, что у {@code @ConfigurationPropertiesScan}. */
    static final class Settings implements ImportBeanDefinitionRegistrar {
        @Override
        public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            Plan plan = ((ConfigurableListableBeanFactory) registry).getBean(PLAN, Plan.class);
            if (plan.settings().isEmpty()) {
                return;
            }
            try {
                Class<?> type = Class.forName("org.springframework.boot.context.properties.ConfigurationPropertiesBeanRegistrar",
                        true, SpringApplication.class.getClassLoader());
                var constructor = type.getDeclaredConstructor(BeanDefinitionRegistry.class);
                constructor.setAccessible(true);
                Object registrar = constructor.newInstance(registry);
                var register = type.getDeclaredMethod("register", Class.class);
                register.setAccessible(true);
                for (Class<?> settings : plan.settings()) {
                    register.invoke(registrar, settings);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Записи настроек не подключились", e);
            }
        }
    }

    /** Приложение собирает проверка: сканирование пакета захватило бы чужие классы, полный список — тяжёл и открывает лишнее. */
    static void refuseScanning(Class<?> type) {
        refuseScanning0(type, List.of(ComponentScan.class, EnableAutoConfiguration.class, ImportAutoConfiguration.class));
    }

    private static void refuseScanning0(Class<?> type, List<Class<? extends java.lang.annotation.Annotation>> refused) {
        for (Class<? extends java.lang.annotation.Annotation> closed : refused) {
            if (AnnotatedElementUtils.hasAnnotation(type, closed)) {
                throw new AssertionError("Над классом " + type.getSimpleName() + " — @" + closed.getSimpleName()
                        + " (или @SpringBootApplication): приложение из ваших классов собирает проверка, уберите аннотацию.");
            }
        }
    }

    /** Класс теста среза: ни своего приложения, ни источников настроек по адресу. */
    static void refuseScanningTest(Class<?> test) {
        refuseScanning0(test, List.of(ComponentScan.class, EnableAutoConfiguration.class));
        for (Class<?> nested : test.getDeclaredClasses()) {
            refuseScanning(nested);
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

    /** Самая глубокая причина ошибки: у ошибок старта Boot полезное — внизу цепочки. */
    public static Throwable root(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root;
    }

    static <T> T inLoader(ClassLoader loader, Supplier<T> action) {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            return action.get();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    // ------------------------------------------------------------------ запущенное приложение

    private final ConfigurableWebApplicationContext context;
    private final ClassLoader loader;
    private final Traffic traffic;
    private final MockMvc mockMvc;
    private final MockMvcTester mvc;

    private BootTask(ConfigurableWebApplicationContext context, Traffic traffic) {
        this.context = context;
        this.loader = context.getClassLoader();
        this.traffic = traffic;
        AtomicReference<MockMvc> built = new AtomicReference<>();
        MockMvcTester tester = inLoader(loader, () -> MockMvcTester.from(context, builder -> {
            builder.addFilters(WebTask.serverPaths());
            builder.addFilters(traffic.asFilter(loader, () -> built.get().getDispatcherServlet(), errorPath()));
            var boot = new SpringBootMockMvcBuilderCustomizer(context);
            boot.setPrint(MockMvcPrint.NONE);
            boot.customize(builder);
            WebMvcProperties mvc = context.getBeanProvider(WebMvcProperties.class).getIfAvailable();
            if (mvc != null) {
                builder.addDispatcherServletCustomizer(servlet -> {
                    servlet.setDispatchOptionsRequest(mvc.isDispatchOptionsRequest());
                    servlet.setDispatchTraceRequest(mvc.isDispatchTraceRequest());
                });
            }
            MockMvc result = builder.build();
            built.set(result);
            return result;
        }));
        this.mockMvc = built.get();
        List<ServerHttpMessageConvertersCustomizer> converters =
                context.getBeanProvider(ServerHttpMessageConvertersCustomizer.class).orderedStream().toList();
        if (!converters.isEmpty()) {
            HttpMessageConverters.ServerBuilder builder = HttpMessageConverters.forServer();
            converters.forEach(c -> c.customize(builder));
            tester = tester.withHttpMessageConverters(builder.build());
        }
        this.mvc = tester;
    }

    private String errorPath() {
        return context.getEnvironment().resolvePlaceholders("${spring.web.error.path:${error.path:/error}}");
    }

    /** Запросы к приложению — с фильтрами Boot и страницей ошибок, как их видит клиент. */
    public MockMvcTester mvc() { return mvc; }

    /** Тот же вход — клиентом {@code RestTestClient}. */
    public RestTestClient rest() { return RestTestClient.bindTo(mockMvc).build(); }

    /** Бин приложения по типу. */
    public <T> T bean(Class<T> type) { return inLoader(loader, () -> context.getBean(type)); }

    /** Имена бинов этого типа: пусто — бина нет, одно — уступил или единственный. */
    public List<String> names(Class<?> type) { return inLoader(loader, () -> List.of(context.getBeanNamesForType(type))); }

    public boolean has(Class<?> type) { return !names(type).isEmpty(); }

    /** Значение настройки, как его видит приложение; {@code null} — нет. */
    public String property(String name) { return context.getEnvironment().getProperty(name); }

    public ConfigurableWebApplicationContext context() { return context; }

    /** Отправить запрос в своём потоке — когда ответ придёт не сразу. */
    public <T> Pending<T> async(Function<BootTask, T> request) {
        return Pending.start("запрос", loader, () -> request.apply(this));
    }

    /**
     * Начать остановку в своём потоке и дождаться, пока приложение перестанет принимать запросы. Начатые запросы сервер
     * ждёт ({@code server.shutdown=graceful} — умолчание Boot), новые получают {@code 503}.
     */
    public Pending<Void> beginStop() {
        Pending<Void> stop = Pending.start("остановка", loader, () -> { context.close(); return null; });
        traffic.awaitRefusing(stop);
        return stop;
    }

    @Override
    public void close() { inLoader(loader, () -> { context.close(); return null; }); }
}
