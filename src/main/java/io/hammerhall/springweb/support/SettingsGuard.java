package io.hammerhall.springweb.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.boot.env.PropertySourceLoader;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.ClassUtils;

/**
 * Настройки решения — не доверенный текст: через них Boot сам открывает файлы, и ни сканер, ни код решения их не
 * называют. Здесь — отказ до запуска, понятным сообщением.
 *
 * <ul>
 *   <li><b>имена</b>: загрузка чужих настроек ({@code spring.config.import} и соседи), источники бинов по адресу,
 *       журнал в файл, баннер из файла, сертификаты, второй порт. Имя сравнивается так, как его читает Boot:
 *       {@code SPRING.config.IM-PORT} — то же самое;</li>
 *   <li><b>значения</b>: адрес ресурса ({@code file:}, {@code jar:}, {@code classpath*:}, {@code configtree:} …) в любом месте
 *       значения, в том числе умолчанием подстановки {@code ${нет:file:…}}. Адреса сайтов и {@code classpath:} — можно.</li>
 * </ul>
 * Проверка идёт дважды: по тексту файла — и по готовому окружению, когда подстановки раскрыты: адрес, собранный из двух
 * настроек, в тексте не виден. Третья стена — {@link ProjectFiles.Resources}: приложение не открывает ресурс по адресу.
 */
final class SettingsGuard {

    private SettingsGuard() {}

    private static final int MAX_FILE = 64 * 1024;

    /** Настройки, которых у решения нет: каждая — сама и всё, что под ней. */
    private static final List<ConfigurationPropertyName> CLOSED = List.of(
            name("spring.config"), name("spring.main.sources"), name("spring.main.web-application-type"),
            name("spring.main.banner-mode"), name("spring.main.keep-alive"), name("spring.main.register-shutdown-hook"),
            name("spring.main.log-startup-info"), name("spring.banner"), name("spring.pid"), name("spring.ssl"),
            name("spring.application.json"), name("spring.application.admin"), name("spring.test"),
            name("context.initializer"), name("context.listener"), name("logging.config"), name("logging.file"),
            name("logging.logback"), name("logging.log4j2"), name("logging.structured"), name("server.ssl"), name("management.server"),
            name("management.endpoint.sbom"), name("management.endpoint.logfile"), name("management.health.diskspace"));

    /** Внутри закрытого — то, что нужно: к какому профилю относится документ. */
    private static final ConfigurationPropertyName ACTIVATE = name("spring.config.activate");

    private static final Pattern ADDRESS = Pattern.compile(
            "(?<![\\w.+-])(file|jar|nested|classpath\\*|configtree|jrt|url|war|zip|vfs|vfsfile|ftp|base64)\\s*:",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern EXPRESSION = Pattern.compile("#\\{");

    /** Настройки, где вместо слова или образца годится имя класса: Boot создал бы объект этого класса. */
    private static final List<ConfigurationPropertyName> BY_CLASS = List.of(
            name("spring.jackson.date-format"), name("spring.jackson.property-naming-strategy"));

    private static ConfigurationPropertyName name(String name) {
        return ConfigurationPropertyName.of(name);
    }

    /** Файл решения — до запуска. */
    static void checkFile(String file, String text) {
        if (text.length() > MAX_FILE) {
            throw refusal(file, "файл больше " + MAX_FILE / 1024 + " КБ");
        }
        PropertySourceLoader loader = loader(file);
        if (loader == null) {
            return;
        }
        List<PropertySource<?>> documents;
        try {
            documents = loader.load(file, new ByteArrayResource(text.getBytes(StandardCharsets.UTF_8), file));
        } catch (IOException | RuntimeException e) {
            throw refusal(file, "не разобрать — " + firstLines(e.getMessage(), 6));
        }
        for (PropertySource<?> document : documents) {
            for (String property : ((EnumerablePropertySource<?>) document).getPropertyNames()) {
                checkName(file, property);
                checkValue(file, property, document.getProperty(property));
            }
        }
    }

    private static PropertySourceLoader loader(String file) {
        if (file.endsWith(".yml") || file.endsWith(".yaml")) {
            return new YamlPropertySourceLoader();
        }
        return file.endsWith(".properties") ? new PropertiesPropertySourceLoader() : null;
    }

    /** Готовое окружение: все источники, значения — с раскрытыми подстановками. */
    static void checkEnvironment(ConfigurableEnvironment environment) {
        for (PropertySource<?> source : environment.getPropertySources()) {
            if (source instanceof EnumerablePropertySource<?> readable) {
                for (String property : readable.getPropertyNames()) {
                    if (!(readable.getProperty(property) instanceof CharSequence raw)) {
                        continue;
                    }
                    String resolved;
                    try {
                        resolved = environment.resolvePlaceholders(raw.toString());
                    } catch (IllegalArgumentException cyclic) {
                        continue;                       // подстановка по кругу: приложение упадёт само, с понятной ошибкой
                    }
                    checkValue("настройки приложения", property, resolved);
                }
            }
        }
    }

    static void checkName(String where, String property) {
        ConfigurationPropertyName name = ConfigurationPropertyName.adapt(property, '.');
        if (ACTIVATE.isAncestorOf(name)) {
            return;
        }
        for (ConfigurationPropertyName closed : CLOSED) {
            if (closed.equals(name) || closed.isAncestorOf(name)) {
                throw refusal(where, "настройка " + property + " в проверке закрыта");
            }
        }
    }

    static void checkValue(String where, String property, Object value) {
        if (value == null) {
            return;
        }
        String text = value.toString();
        if (isAddress(text)) {
            throw refusal(where, "в настройке " + property + " — адрес файла; решение в проверке файлов не открывает");
        }
        if (BY_CLASS.contains(ConfigurationPropertyName.adapt(property, '.')) && ClassUtils.isPresent(text.strip(), null)) {
            throw refusal(where, "в настройке " + property + " — имя класса; в проверке она принимает слово или образец");
        }
        if (EXPRESSION.matcher(text).find()) {
            throw refusal(where, "в настройке " + property + " — выражение #{…}; в проверке выражения выключены");
        }
    }

    /** Адрес ресурса, который открыл бы Spring: всё, кроме {@code classpath:} и адресов сайтов. */
    static boolean isAddress(String text) {
        return ADDRESS.matcher(text.toLowerCase(Locale.ROOT)).find();
    }

    /** Типы значений, которые Binder сам читает по строке: файл, поток, адрес, ресурс, класс. */
    private static final Set<Class<?>> REJECTED_SETTING_TYPES = Set.of(
            java.io.InputStream.class, java.io.Reader.class, java.io.File.class, java.nio.file.Path.class,
            java.net.URL.class, org.springframework.core.io.Resource.class,
            org.springframework.core.io.InputStreamSource.class, Class.class);

    /**
     * Запись {@code @ConfigurationProperties} не должна связываться с файлом или потоком: {@code Binder} открыл бы его по
     * строке настройки, мимо редакторов и мимо сканера. Проверяются все поля и компоненты записи, вглубь — элементы списков,
     * множеств, словарей и массивов, и вложенные записи настроек.
     */
    static void checkSettingsType(Class<?> type) {
        checkSettingsType(type, type, new java.util.HashSet<>());
    }

    private static void checkSettingsType(Class<?> root, Class<?> type, Set<Class<?>> seen) {
        if (type == null || !seen.add(type)) {
            return;
        }
        for (java.lang.reflect.RecordComponent component : type.isRecord() ? type.getRecordComponents()
                : new java.lang.reflect.RecordComponent[0]) {
            checkType(root, component.getName(), component.getGenericType(), seen);
        }
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                checkType(root, field.getName(), field.getGenericType(), seen);
            }
        }
    }

    private static void checkType(Class<?> root, String name, java.lang.reflect.Type type, Set<Class<?>> seen) {
        switch (type) {
            case Class<?> c when c.isArray() -> checkType(root, name, c.getComponentType(), seen);
            case Class<?> c -> {
                if (REJECTED_SETTING_TYPES.stream().anyMatch(bad -> bad.isAssignableFrom(c))) {
                    throw refusal(root.getSimpleName(), "настройка " + name + " имеет тип " + c.getSimpleName()
                            + " — Spring открыл бы по ней файл; принимайте строку, число или свою запись");
                }
                if (c.isRecord() || c.getName().startsWith(root.getPackageName())) {
                    checkSettingsType(root, c, seen);        // вложенная запись настроек того же проекта
                }
            }
            case java.lang.reflect.ParameterizedType p -> {
                for (java.lang.reflect.Type argument : p.getActualTypeArguments()) {
                    checkType(root, name, argument, seen);
                }
                checkType(root, name, p.getRawType(), seen);
            }
            case java.lang.reflect.GenericArrayType a -> checkType(root, name, a.getGenericComponentType(), seen);
            default -> { }
        }
    }

    static AssertionError refusal(String where, String why) {
        return new AssertionError(where + ": " + why + ".");
    }

    static String firstLines(String text, int lines) {
        return text == null ? "без пояснения" : String.join("\n", text.lines().limit(lines).toList());
    }
}
