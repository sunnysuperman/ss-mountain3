package com.sunnysuperman.mountain.locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class LocaleBundlesTest {
    @Test
    void loadsLocalesFromClasspathPropertiesWithoutIndex() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                LocaleAutoConfiguration.class)) {
            LocaleBundles bundles = context.getBean(LocaleBundles.class);
            assertEquals(List.of("zh_CN", "en_US", "fr_FR"), bundles.getSupportedLocales());
            assertEquals("zh_CN", bundles.getDefaultLocale());
            assertEquals("Une erreur est survenue, veuillez réessayer", bundles.get("fr_FR", "err.1"));
            assertEquals(bundles.get("zh_CN", "err.1"), bundles.get(null, "err.1"));
        }
    }

    @Test
    void annotationSelectsEnabledAndDefaultLocales() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(EnglishOnly.class)
                .web(WebApplicationType.NONE).properties("spring.main.banner-mode=off").run()) {
            LocaleBundles bundles = context.getBean(LocaleBundles.class);
            assertEquals(List.of("en_US"), bundles.getSupportedLocales());
            assertEquals("en_US", bundles.getDefaultLocale());
            assertEquals(bundles.get("en_US", "err.1"), bundles.get(null, "err.1"));
            assertEquals(1, context.getBeansOfType(LocaleBundles.class).size());
            assertEquals(bundles.get("en_US", "err.1"), context.getBean(ErrorLocaleBundle.class)
                    .getErrorMsg(new com.sunnysuperman.mountain.lang.exception.service.RuntimeServiceException()));
        }
    }

    @Test
    void rejectsInvalidLocaleSelection() {
        List<String> english = List.of("en_US");
        List<String> missing = List.of("de_DE");
        assertThrows(IllegalArgumentException.class, () -> new LocaleBundles(english, "zh_CN"));
        assertThrows(IllegalArgumentException.class, () -> new LocaleBundles(missing, "de_DE"));
    }

    @Test
    void discoversPropertiesInsideJar(@TempDir Path directory) throws IOException {
        Path jar = directory.resolve("locale-test.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("res/locale/"));
            output.closeEntry();
            output.putNextEntry(new JarEntry("res/locale/it_IT.properties"));
            output.write("err.1=Errore".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
            output.putNextEntry(new JarEntry("res/locale/notes.txt"));
            output.closeEntry();
        }
        try (URLClassLoader loader = new URLClassLoader(new URL[] { jar.toUri().toURL() }, null)) {
            assertEquals(Set.of("it_IT"), LocaleBundles.discoverLocales(loader));
        }
    }

    @SpringBootConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EnableLocales(locales = { "en_US" }, defaultLocale = "en_US")
    static class EnglishOnly {
    }
}
