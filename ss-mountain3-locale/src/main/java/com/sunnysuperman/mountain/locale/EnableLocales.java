package com.sunnysuperman.mountain.locale;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Import;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(LocaleDefinitionRegistrar.class)
public @interface EnableLocales {
    String[] locales();

    String defaultLocale();
}
