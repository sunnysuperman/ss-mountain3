package com.sunnysuperman.mountain.boot;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

public class ComponentManager implements ApplicationContextAware {
    private static final AtomicReference<ApplicationContext> APPLICATION_CONTEXT = new AtomicReference<>();

    public static Object get(String name) {
        return context().getBean(name);
    }

    public static <T> T get(Class<T> type) {
        return context().getBean(type);
    }

    public static <T> Collection<T> findForList(Class<T> type) {
        return context().getBeansOfType(type).values();
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        APPLICATION_CONTEXT.set(applicationContext);
    }

    private static ApplicationContext context() {
        ApplicationContext applicationContext = APPLICATION_CONTEXT.get();
        if (applicationContext == null) {
            throw new IllegalStateException("Spring ApplicationContext 尚未初始化");
        }
        return applicationContext;
    }
}
