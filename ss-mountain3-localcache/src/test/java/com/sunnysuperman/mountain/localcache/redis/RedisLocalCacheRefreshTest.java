package com.sunnysuperman.mountain.localcache.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class RedisLocalCacheRefreshTest {
    @Test
    void attemptsRefreshTwiceByDefault() {
        RedisLocalCacheProperties properties = new RedisLocalCacheProperties();
        properties.setHost("127.0.0.1");
        RedisLocalCacheConnectionPool connections = new RedisLocalCacheConnectionPool(properties);
        AtomicInteger attempts = new AtomicInteger();
        RedisLocalCache<String> cache = new RedisLocalCache<>("test", () -> "value", connections) {
            @Override
            public void reload() {
                if (attempts.incrementAndGet() == 1) {
                    throw new IllegalStateException("Temporary refresh failure");
                }
            }
        };
        try {
            cache.requestRefresh(Runnable::run);
            assertEquals(2, attempts.get());
        } finally {
            connections.getSubscriber().close();
            connections.getPool().close();
        }
    }

    @Test
    void refreshesBeforeFirstReadAndRetainsInvalidationsAfterStop() throws InterruptedException {
        RedisLocalCacheProperties properties = new RedisLocalCacheProperties();
        properties.setHost("127.0.0.1");
        RedisLocalCacheConnectionPool connections = new RedisLocalCacheConnectionPool(properties);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch refreshedAgain = new CountDownLatch(1);
        AtomicInteger refreshCount = new AtomicInteger();
        RedisLocalCache<String> cache = new RedisLocalCache<>("test", () -> "value", connections) {
            @Override
            public void reload() {
                if (refreshCount.incrementAndGet() == 1) {
                    started.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting for concurrent invalidation");
                        }
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(ex);
                    }
                } else {
                    refreshedAgain.countDown();
                }
            }
        };
        try (var executor = Executors.newSingleThreadExecutor()) {
            cache.requestRefresh(executor);
            assertTrue(started.await(5, TimeUnit.SECONDS));
            for (int i = 0; i < 100; i++) {
                cache.requestRefresh(executor);
            }
            cache.stop();
            release.countDown();
            assertTrue(refreshedAgain.await(5, TimeUnit.SECONDS));
            assertEquals(2, refreshCount.get());
        } finally {
            release.countDown();
            connections.getSubscriber().close();
            connections.getPool().close();
        }
    }
}
