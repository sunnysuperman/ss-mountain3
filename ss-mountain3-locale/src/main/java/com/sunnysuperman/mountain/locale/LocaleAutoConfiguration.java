package com.sunnysuperman.mountain.locale;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class LocaleAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(LocaleBundles.class)
    public LocaleBundles localeBundles() {
        return LocaleBundles.discoverAndCreate();
    }

    @Bean
    @ConditionalOnMissingBean(ErrorLocaleBundle.class)
    public ErrorLocaleBundle errorLocaleBundle(LocaleBundles localeBundles) {
        return new ErrorLocaleBundle(localeBundles);
    }
}
