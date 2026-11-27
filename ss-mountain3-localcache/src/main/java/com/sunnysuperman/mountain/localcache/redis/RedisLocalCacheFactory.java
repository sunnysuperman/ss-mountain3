package com.sunnysuperman.mountain.localcache.redis;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.localcache.LocalCache;

import jakarta.annotation.PreDestroy;

public class RedisLocalCacheFactory {
    private RedisLocalCacheConnectionPool connectionPool;
    private EnvHelper envHelper;
    private Set<String> registeredKeys = new HashSet<>();
    private List<RedisLocalCache<?>> cacheList = new ArrayList<>();
    private ScheduledExecutorService scheduler;

    public RedisLocalCacheFactory(RedisLocalCacheProperties props, EnvHelper envHelper) {
        super();
        this.connectionPool = new RedisLocalCacheConnectionPool(props);
        this.envHelper = envHelper;
    }

    @PreDestroy
    public synchronized void stopAll() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        connectionPool.getSubscriber().close();
        cacheList.forEach(RedisLocalCache::stop);
        connectionPool.getPool().close();
    }

    public synchronized <T> LocalCache<T> create(String key, Supplier<T> supplier, boolean loadOnCreated,
            int reloadIntervalInSeconds) {
        if (Str.isEmpty(key)) {
            throw new IllegalArgumentException("Bad cache key");
        }
        if (!registeredKeys.add(key)) {
            throw new IllegalArgumentException("Duplicate cache key: " + key);
        }
        String canonicalKey = getPrefix(connectionPool.getProps()) + key;
        RedisLocalCache<T> cache = new RedisLocalCache<>(canonicalKey, supplier, connectionPool);
        try {
            cache.start(loadOnCreated);
        } catch (RuntimeException ex) {
            registeredKeys.remove(key);
            throw ex;
        }
        cacheList.add(cache);
        scheduleReloading(cache, reloadIntervalInSeconds);
        return cache;
    }

    private String getPrefix(RedisLocalCacheProperties props) {
        StringBuilder b = new StringBuilder();
        if (props.isUseProfileAsNamespace()) {
            b.append(Str.or(props.getProfile(), envHelper.getProfile())).append(':');
        }
        if (props.isUseAppNameAsNamespace()) {
            b.append(Str.or(props.getAppName(), envHelper.getApplicationName())).append(':');
        }
        return b.toString();
    }

    private void scheduleReloading(RedisLocalCache<?> cache, int reloadIntervalInSeconds) {
        if (reloadIntervalInSeconds <= 0) {
            return;
        }
        if (scheduler == null) {
            scheduler = Executors.newSingleThreadScheduledExecutor(
                    Thread.ofPlatform().daemon(true).name("ss-mountain-localcache-reconcile").factory());
        }
        // 定时对账覆盖订阅断线时遗漏的通知，版本未变化时不会重新加载。
        scheduler.scheduleWithFixedDelay(() -> connectionPool.getSubscriber().reconcile(cache), reloadIntervalInSeconds,
                reloadIntervalInSeconds, TimeUnit.SECONDS);
    }
}
