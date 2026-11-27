package com.sunnysuperman.mountain.lang.concurrent;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

public class Flag {
    private final String name;

    private final Logger logger;

    private final BooleanLock lock = new BooleanLock(false);

    public Flag() {
        name = null;
        logger = null;
    }

    public Flag(String name, Logger logger) {
        this.name = Objects.requireNonNull(name);
        this.logger = Objects.requireNonNull(logger);
    }

    public Flag(Class<?> clazz, Logger logger) {
        this(clazz.getSimpleName(), logger);
    }

    public boolean waitUntilTrue(long msTimeout) {
        long startedAt = System.nanoTime();
        try {
            return lock.waitUntilTrue(msTimeout);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new UnexpectedException(exception);
        } finally {
            if (logger != null && logger.isInfoEnabled()) {
                logger.info("Flag '{}' finished waiting after {}ms", name,
                        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
            }
        }
    }

    public void setAsTrue() {
        lock.setValue(true);
    }

    public boolean isTrue() {
        return lock.isTrue();
    }
}
