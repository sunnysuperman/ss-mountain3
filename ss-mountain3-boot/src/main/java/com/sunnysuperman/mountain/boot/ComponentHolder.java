package com.sunnysuperman.mountain.boot;

import java.util.concurrent.atomic.AtomicReference;

public class ComponentHolder<T> {
    private final Class<T> type;
    private final AtomicReference<T> component = new AtomicReference<>();

    public ComponentHolder(Class<T> type) {
        this.type = type;
    }

    public T get() {
        T value = component.get();
        if (value == null) {
            value = ComponentManager.get(type);
            if (!component.compareAndSet(null, value)) {
                value = component.get();
            }
        }
        return value;
    }
}
