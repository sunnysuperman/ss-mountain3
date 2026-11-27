package com.sunnysuperman.mountain.locale;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.type.AnnotationMetadata;

public class LocaleDefinitionRegistrar implements ImportBeanDefinitionRegistrar {
    @Override
    public void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry) {
        Map<String, Object> attributes = importingClassMetadata.getAnnotationAttributes(EnableLocales.class.getName());
        if (attributes == null) {
            return;
        }
        String[] locales = (String[]) attributes.get("locales");
        String defaultLocale = (String) attributes.get("defaultLocale");
        registry.registerBeanDefinition("localeBundles",
                BeanDefinitionBuilder.genericBeanDefinition(LocaleBundles.class)
                        .addConstructorArgValue(List.of(locales)).addConstructorArgValue(defaultLocale)
                        .getBeanDefinition());
    }
}
