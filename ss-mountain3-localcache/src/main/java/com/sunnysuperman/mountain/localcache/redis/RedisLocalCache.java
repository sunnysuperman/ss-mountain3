package com.sunnysuperman.mountain.localcache.redis;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.localcache.LocalCache;

import redis.clients.jedis.Jedis;

/** 通过 Redis 发布订阅同步的本地缓存。 */
public class RedisLocalCache<T> implements LocalCache<T> {
    private static final Logger LOG = LoggerFactory.getLogger(RedisLocalCache.class);

    private static final String VERSION_UPDATE_SCRIPT = """
            local current = tonumber(redis.call('GET', KEYS[1]) or '0')
            local newValue = (current + 1) % 10000001
            redis.call('SET', KEYS[1], newValue)
            redis.call('PUBLISH', ARGV[1], tostring(newValue))
            return newValue
            """;

    private final String key;
    private final Supplier<T> supplier;
    private final RedisLocalCacheConnectionPool connectionPool;
    // 非零表示已有刷新任务；计数差值保留任务执行期间的新请求。
    private final AtomicLong refreshRequests = new AtomicLong();
    private final AtomicReference<T> value = new AtomicReference<>();
    private long version = -1;

    public RedisLocalCache(String key, Supplier<T> supplier, RedisLocalCacheConnectionPool connectionPool) {
        super();
        this.key = key;
        this.supplier = supplier;
        this.connectionPool = connectionPool;
    }

    @Override
    public T find() {
        // 首次读取同步加载；若与后台刷新并发，doUpdate 会串行检查版本。
        if (value.get() == null) {
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-localcache] Loading cache {}", key);
            }
            doUpdate();
        }
        return value.get();
    }

    @Override
    public void update() {
        // 版本在 0 到 10000000 之间循环，递增和发布操作在 Redis 中原子执行。
        try (Jedis connection = connectionPool.getConnection()) {
            Object newVersion = connection.eval(VERSION_UPDATE_SCRIPT, List.of(versionKey()), List.of(key));
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-localcache] Published invalidation for {} at version {}", key, newVersion);
            }
        }
    }

    @Override
    public void reload() {
        // 订阅通知和定时对账都走版本检查，版本未变化时不会重复加载数据。
        doUpdate();
    }

    public void start(boolean load) {
        if (load) {
            find();
        }
        // 注册后订阅器会对账，补上注册和订阅生效之间可能遗漏的通知。
        connectionPool.getSubscriber().register(this);
    }

    public void stop() {
        // 注销只阻止后续通知，已经排队的刷新允许完成。
        connectionPool.getSubscriber().unregister(this);
    }

    public String getKey() {
        return key;
    }

    public Supplier<T> getSupplier() {
        return supplier;
    }

    void requestRefresh(Executor executor) {
        // 仅 0 到 1 的转换提交任务；其余请求留给当前任务合并。
        if (refreshRequests.getAndIncrement() == 0) {
            submitRefresh(executor);
        }
    }

    private void submitRefresh(Executor executor) {
        try {
            executor.execute(() -> refreshOnce(executor));
        } catch (RejectedExecutionException ex) {
            // 线程池拒绝任务后清空计数，让后续通知可以重新尝试提交。
            refreshRequests.set(0);
            LOG.warn("[ss-mountain-localcache] Cache refresh rejected for {}", key, ex);
        }
    }

    private void refreshOnce(Executor executor) {
        // 只消费任务开始前的请求；刷新期间到达的请求留给下一轮。
        long requests = refreshRequests.get();
        try {
            int retryCount = connectionPool.getProps().getRefreshRetryCount();
            // 首次失败后立即重试，避免等待下一个定时对账周期。
            for (long attempt = 1; attempt <= retryCount; attempt++) {
                try {
                    reload();
                    return;
                } catch (RuntimeException ex) {
                    if (attempt == retryCount) {
                        LOG.error("[ss-mountain-localcache] Cache refresh failed for {} after {} attempts", key,
                                attempt, ex);
                    }
                }
            }
        } finally {
            // 未消费的请求合并成下一次任务，让其他缓存有机会使用工作线程。
            if (refreshRequests.addAndGet(-requests) > 0) {
                submitRefresh(executor);
            }
        }
    }

    private synchronized void doUpdate() {
        // 串行比较 Redis 版本；首次加载或版本变化时才调用 supplier。
        long currentVersion = getCurrentVersion();
        if (value.get() != null && currentVersion == version) {
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-localcache] Cache unchanged: {}", key);
            }
            return;
        }
        if (LOG.isInfoEnabled()) {
            LOG.info("[ss-mountain-localcache] Updating cache {}: {} -> {}", key, version, currentVersion);
        }
        // 数据加载成功后再记录版本，失败时后续请求仍可重试。
        value.set(supplier.get());
        version = currentVersion;
    }

    private String versionKey() {
        return key + "_v";
    }

    private long getCurrentVersion() {
        // 版本键尚不存在时按初始版本 0 处理。
        try (Jedis connection = connectionPool.getConnection()) {
            return Long.parseLong(Str.or(connection.get(versionKey()), "0"));
        }
    }
}
