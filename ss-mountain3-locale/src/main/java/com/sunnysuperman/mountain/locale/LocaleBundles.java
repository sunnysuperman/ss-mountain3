package com.sunnysuperman.mountain.locale;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.exception.Exceptions;
import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.utils.IOUtil;
import com.sunnysuperman.mountain.lang.utils.R;
import com.sunnysuperman.mountain.lang.utils.Str;

public class LocaleBundles {
    public static final String LOCALE_ZH_CN = "zh_CN";

    private static final Logger LOG = LoggerFactory.getLogger(LocaleBundles.class);

    private static final String RESOURCE_DIRECTORY = "res/locale/";

    private final String defaultLocale;

    private final List<String> supportedLocales;

    private final SimpleLocaleBundle bundle;

    public LocaleBundles(List<String> locales, String defaultLocale) {
        if (locales == null || locales.isEmpty() || defaultLocale == null || !locales.contains(defaultLocale)) {
            throw new IllegalArgumentException("Default locale must be one of the enabled locales");
        }
        Set<String> uniqueLocales = new TreeSet<>(locales);
        if (uniqueLocales.size() != locales.size()) {
            throw new IllegalArgumentException("Enabled locales contain duplicates");
        }
        List<String> orderedLocales = new ArrayList<>(locales);
        orderedLocales.remove(defaultLocale);
        orderedLocales.addFirst(defaultLocale);
        this.defaultLocale = defaultLocale;
        this.supportedLocales = List.copyOf(orderedLocales);
        this.bundle = createBundle(orderedLocales, defaultLocale);
        if (LOG.isInfoEnabled()) {
            LOG.info(">>>[ss-mountain-locale] Initialized locales: {}, default locale: {}",
                    String.join(",", orderedLocales), defaultLocale);
        }
    }

    private LocaleBundles() {
        this.defaultLocale = null;
        this.supportedLocales = List.of();
        this.bundle = null;
    }

    public static LocaleBundles discoverAndCreate() {
        try {
            Set<String> locales = discoverLocales();
            if (locales.isEmpty()) {
                LOG.info(">>>[ss-mountain-locale] Initializing locale resources");
                LOG.info(">>>[ss-mountain-locale] Initialized with no locale resources");
                return new LocaleBundles();
            }
            String defaultLocale = locales.contains(LOCALE_ZH_CN) ? LOCALE_ZH_CN : locales.iterator().next();
            return new LocaleBundles(new ArrayList<>(locales), defaultLocale);
        } catch (IOException e) {
            throw Exceptions.wrapRuntimeException(e);
        }
    }

    public boolean containsKey(String key) {
        return ensureBundle().containsKey(key);
    }

    public String get(String locale, String key) {
        return ensureBundle().getWithParams(locale == null ? defaultLocale : locale, key, null);
    }

    public String getWithParams(String locale, String key, Map<String, Object> context) {
        if (context == null) {
            context = Collections.emptyMap();
        }
        return ensureBundle().getWithParams(locale == null ? defaultLocale : locale, key, context);
    }

    public String getWithArrayParams(String locale, String key, Object[] params) {
        return ensureBundle().getWithArrayParams(locale == null ? defaultLocale : locale, key, params);
    }

    public String getDefaultLocale() {
        return defaultLocale;
    }

    public List<String> getSupportedLocales() {
        return supportedLocales;
    }

    static Set<String> discoverLocales() throws IOException {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = LocaleBundles.class.getClassLoader();
        }
        return discoverLocales(classLoader);
    }

    static Set<String> discoverLocales(ClassLoader classLoader) throws IOException {
        Set<String> locales = new TreeSet<>();
        Enumeration<URL> resources = classLoader.getResources(RESOURCE_DIRECTORY);
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if ("file".equals(resource.getProtocol())) {
                discoverFileLocales(resource, locales);
            } else if (resource.openConnection() instanceof JarURLConnection connection) {
                discoverJarLocales(connection, locales);
            } else {
                throw new IOException("Unsupported locale resource URL: " + resource);
            }
        }
        return locales;
    }

    private static void discoverFileLocales(URL resource, Set<String> locales) throws IOException {
        try (Stream<Path> files = Files.list(Path.of(resource.toURI()))) {
            files.filter(Files::isRegularFile).forEach(path -> addLocale(path.getFileName().toString(), locales));
        } catch (URISyntaxException e) {
            throw new IOException("Invalid locale resource URL: " + resource, e);
        }
    }

    private static void discoverJarLocales(JarURLConnection connection, Set<String> locales) throws IOException {
        String directory = connection.getEntryName();
        if (directory == null) {
            directory = RESOURCE_DIRECTORY;
        } else if (!directory.endsWith("/")) {
            directory += "/";
        }
        JarFile jar = connection.getJarFile();
        Enumeration<JarEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            JarEntry entry = entries.nextElement();
            String name = entry.getName();
            if (entry.isDirectory() || !name.startsWith(directory)) {
                continue;
            }
            String fileName = name.substring(directory.length());
            if (!fileName.contains("/")) {
                addLocale(fileName, locales);
            }
        }
    }

    private static void addLocale(String fileName, Set<String> locales) {
        String extension = ".properties";
        if (fileName.endsWith(extension) && fileName.length() > extension.length()) {
            locales.add(fileName.substring(0, fileName.length() - extension.length()));
        }
    }

    private static SimpleLocaleBundle createBundle(List<String> locales, String defaultLocale) {
        LocaleBundleOptions options = new LocaleBundleOptions();
        options.setDefaultLocale(defaultLocale);
        options.setPrefLocales(locales.toArray(String[]::new));
        options.setCompileStartToken("{");
        options.setCompileEndToken("}");
        SimpleLocaleBundle result = new SimpleLocaleBundle(options);
        for (String locale : locales) {
            boolean found = R.read("locale/" + locale + ".properties", in -> {
                Map<String, String> props;
                try {
                    props = IOUtil.readProperties(in, StandardCharsets.UTF_8, false);
                } catch (IOException e) {
                    throw Exceptions.wrapRuntimeException(e);
                }
                for (Entry<String, String> entry : props.entrySet()) {
                    String key = Str.trimToNull(entry.getKey());
                    String value = Str.trimToNull(entry.getValue());
                    if (key != null && value != null) {
                        result.put(key, locale, value);
                    }
                }
            });
            if (!found) {
                throw new IllegalArgumentException("No locale properties found for: " + locale);
            }
        }
        result.finishPut();
        return result;
    }

    private SimpleLocaleBundle ensureBundle() {
        if (bundle == null) {
            throw new UnexpectedException("未初始化LocaleBundle，请确认res/locale目录下是否存在语言属性文件");
        }
        return bundle;
    }
}
