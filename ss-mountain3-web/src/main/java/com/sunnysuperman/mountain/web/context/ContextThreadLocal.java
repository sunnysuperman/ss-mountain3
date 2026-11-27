package com.sunnysuperman.mountain.web.context;

public class ContextThreadLocal extends ThreadLocal<Context> {
    private static final ContextThreadLocal INSTANCE = new ContextThreadLocal();

    private ContextThreadLocal() {
    }

    public static ContextThreadLocal getInstance() {
        return INSTANCE;
    }
}
