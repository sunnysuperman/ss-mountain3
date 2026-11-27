package com.sunnysuperman.mountain.boot;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.util.StringUtils;

public class BootProperties implements BeanFactoryAware {
    // 开发者模式，启用开发接口、启动校验和 MQ 开发行为。
    private boolean development;
    // 是否严格模式
    private boolean strictMode = true;
    // 扫描包
    private String[] scanPackages;

    private ConfigurableListableBeanFactory beanFactory;

    private final AtomicReference<List<String>> inferredScanPackages = new AtomicReference<>();

    @Override
    public void setBeanFactory(BeanFactory beanFactory) {
        if (beanFactory instanceof ConfigurableListableBeanFactory listable) {
            this.beanFactory = listable;
        }
    }

    public boolean isDevelopment() {
        return development;
    }

    public void setDevelopment(boolean development) {
        this.development = development;
    }

    public boolean isStrictMode() {
        return strictMode;
    }

    public void setStrictMode(boolean strictMode) {
        this.strictMode = strictMode;
    }

    public String[] getScanPackages() {
        if (scanPackages != null && scanPackages.length > 0) {
            return scanPackages;
        }
        if (beanFactory == null) {
            return scanPackages;
        }
        List<String> inferred = inferredScanPackages.get();
        if (inferred == null) {
            inferredScanPackages.compareAndSet(null, discoverScanPackages());
            inferred = inferredScanPackages.get();
        }
        return inferred.toArray(String[]::new);
    }

    public void setScanPackages(String[] scanPackages) {
        this.scanPackages = scanPackages;
    }

    private List<String> discoverScanPackages() {
        Set<String> packages = new LinkedHashSet<>();
        for (String name : beanFactory.getBeanDefinitionNames()) {
            SpringBootApplication application = beanFactory.findAnnotationOnBean(name, SpringBootApplication.class,
                    false);
            if (application == null) {
                continue;
            }
            for (String expression : application.scanBasePackages()) {
                String resolved = beanFactory.resolveEmbeddedValue(expression);
                if (resolved != null) {
                    Arrays.stream(StringUtils.tokenizeToStringArray(resolved, ",; \t\n")).forEach(packages::add);
                }
            }
            for (Class<?> marker : application.scanBasePackageClasses()) {
                packages.add(marker.getPackageName());
            }
        }
        if (packages.isEmpty() && AutoConfigurationPackages.has(beanFactory)) {
            packages.addAll(AutoConfigurationPackages.get(beanFactory));
        }
        return List.copyOf(packages);
    }
}
