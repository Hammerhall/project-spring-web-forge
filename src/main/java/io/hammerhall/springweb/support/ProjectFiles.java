package io.hammerhall.springweb.support;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;

/**
 * Файлы проекта, которые решение написало строками ({@link ResourceFile}), — в памяти, без диска: файловая система
 * проверки только для чтения. Приложение видит их через загрузчик классов, как обычные файлы из
 * {@code src/main/resources}: настройки, тексты сообщений, страницы.
 */
final class ProjectFiles {

    private static final Pattern SETTINGS = Pattern.compile("application(-[\\w.-]+)?\\.(yml|yaml|properties)");
    private static final Pattern TEXTS = Pattern.compile("[a-z][a-z0-9-]*(_[a-z]{2}(_[A-Z]{2})?)?\\.properties");
    private static final Pattern PAGES = Pattern.compile("(static|public)/[\\w-]+([./][\\w-]+)*");

    private final Map<String, byte[]> files = new LinkedHashMap<>();
    private final Map<String, ClassLoader> stands = new LinkedHashMap<>();

    /** Собрать файлы задачи: строки с {@link ResourceFile} в самом классе задачи и во вложенных. */
    static ProjectFiles of(Class<?> task) {
        ProjectFiles files = new ProjectFiles();
        files.collect(task);
        return files;
    }

    private void collect(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            ResourceFile file = field.getAnnotation(ResourceFile.class);
            if (file == null) {
                continue;
            }
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != String.class) {
                throw SettingsGuard.refusal(file.value(), "поле " + field.getName() + " должно быть static String");
            }
            try {
                field.setAccessible(true);
                add(file.value(), (String) field.get(null));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        for (Class<?> nested : type.getDeclaredClasses()) {
            collect(nested);
        }
    }

    void add(String path, String text) {
        if (!SETTINGS.matcher(path).matches() && !TEXTS.matcher(path).matches() && !PAGES.matcher(path).matches()) {
            throw SettingsGuard.refusal(path, "такого файла в проверке нет: можно application.yml, application-<профиль>.yml,"
                    + " messages*.properties и страницы static/…");
        }
        if (text == null) {
            throw SettingsGuard.refusal(path, "текст файла — null");
        }
        if (files.putIfAbsent(path, text.getBytes(StandardCharsets.UTF_8)) != null) {
            throw SettingsGuard.refusal(path, "файл описан дважды");
        }
        if (SETTINGS.matcher(path).matches()) {
            SettingsGuard.checkFile(path, text);
        }
    }

    /**
     * Класс приложения из закрытого теста: контроллер стенда, стартер соседа. Загрузчик закрытых тестов файлов не отдаёт, а
     * загрузчик решения о них не знает, поэтому Spring не нашёл бы такой класс ни по имени, ни по файлу.
     */
    void stand(Class<?> type) {
        stands.put(type.getNestHost().getName(), type.getClassLoader());
        files.put(ClassOutline.path(type), ClassOutline.of(type));
    }

    Resources resources(ClassLoader solution) {
        return new Resources(new Loader(solution, files, stands));
    }

    /**
     * Загрузчик приложения: классы — у загрузчика решения, сверх них — файлы проекта. О закрытых тестах он не знает, как и
     * загрузчик решения; исключение — стенды, классы которых проверка сама положила в приложение.
     */
    static final class Loader extends ClassLoader {

        private final Map<String, byte[]> files;
        private final Map<String, ClassLoader> stands;

        private Loader(ClassLoader solution, Map<String, byte[]> files, Map<String, ClassLoader> stands) {
            super("application", solution);
            this.files = Map.copyOf(files);
            this.stands = Map.copyOf(stands);
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            int nested = name.indexOf('$');
            ClassLoader stand = stands.get(nested < 0 ? name : name.substring(0, nested));
            return stand != null ? stand.loadClass(name) : super.findClass(name);
        }

        @Override
        public URL getResource(String name) {
            URL own = own(name);
            return own != null ? own : super.getResource(name);
        }

        @Override
        public Enumeration<URL> getResources(String name) throws IOException {
            URL own = own(name);
            return own != null ? Collections.enumeration(Collections.singleton(own)) : super.getResources(name);
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            byte[] bytes = files.get(name);
            return bytes != null ? new ByteArrayInputStream(bytes) : super.getResourceAsStream(name);
        }

        private URL own(String name) {
            byte[] bytes = files.get(name);
            if (bytes == null) {
                return null;
            }
            try {
                return URL.of(URI.create("project:/" + name), new InMemory(bytes));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static final class InMemory extends URLStreamHandler {

        private final byte[] bytes;

        private InMemory(byte[] bytes) { this.bytes = bytes; }

        @Override
        protected URLConnection openConnection(URL url) {
            return new URLConnection(url) {
                @Override public void connect() {}
                @Override public InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
                @Override public long getContentLengthLong() { return bytes.length; }
                @Override public int getContentLength() { return bytes.length; }
            };
        }
    }

    /** Ресурсы приложения: только из загрузчика. Адрес с любой другой схемой — отказ, откуда бы он ни пришёл. */
    static final class Resources extends DefaultResourceLoader {

        private static final Pattern SCHEME = Pattern.compile("^\\s*[a-zA-Z][a-zA-Z0-9+.*-]*:.*", Pattern.DOTALL);

        private Resources(ClassLoader loader) { super(loader); }

        @Override
        public Resource getResource(String location) {
            if (SCHEME.matcher(location).matches() && !location.startsWith(CLASSPATH_URL_PREFIX)) {
                throw new IllegalArgumentException("Ресурс по адресу в проверке закрыт: " + location);
            }
            return super.getResource(location);
        }
    }
}
