package com.sunnysuperman.mountain.localcache.redis;

import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPubSub;

/** 同一连接池的所有本地缓存共享一个订阅连接。 */
final class RedisLocalCacheSubscriber implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(RedisLocalCacheSubscriber.class);

    private final RedisLocalCacheProperties properties;
    private final Map<String, RedisLocalCache<?>> caches = new HashMap<>();
    private final ExecutorService refreshExecutor;
    private Thread worker;
    private Jedis redisConnection;
    private long revision;
    private boolean closed;

    RedisLocalCacheSubscriber(RedisLocalCacheProperties properties) {
        if (properties.getRefreshThreadCount() <= 0 || properties.getRefreshQueueCapacity() <= 0
                || properties.getRefreshRetryCount() < 0) {
            throw new IllegalArgumentException("Invalid local cache refresh configuration");
        }
        this.properties = properties;
        int threadCount = properties.getRefreshThreadCount();
        // 队列满时由提交通知的线程执行刷新，避免丢失失效消息；关闭后仍拒绝新任务。
        this.refreshExecutor = new ThreadPoolExecutor(threadCount, threadCount, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(properties.getRefreshQueueCapacity()),
                Thread.ofPlatform().daemon(true).name("ss-mountain-localcache-refresh-", 1).factory(), (task, pool) -> {
                    if (pool.isShutdown()) {
                        throw new RejectedExecutionException("Local cache refresh executor is closed");
                    }
                    task.run();
                });
    }

    @Override
    public synchronized void close() {
        closed = true;
        revision++;
        disconnect();
        notifyAll();
        refreshExecutor.shutdownNow();
    }

    synchronized void register(RedisLocalCache<?> cache) {
        if (closed) {
            throw new IllegalStateException("Local cache subscriber is closed");
        }
        if (caches.putIfAbsent(cache.getKey(), cache) != null) {
            throw new IllegalArgumentException("Duplicate local cache channel: " + cache.getKey());
        }
        revision++;
        disconnect();
        if (worker == null) {
            worker = Thread.ofPlatform().daemon(true).name("ss-mountain-localcache-subscription")
                    .start(this::subscribe);
        }
        notifyAll();
    }

    synchronized void unregister(RedisLocalCache<?> cache) {
        if (caches.remove(cache.getKey(), cache)) {
            revision++;
            disconnect();
            notifyAll();
        }
    }

    void reconcile(RedisLocalCache<?> cache) {
        // 只对仍注册的缓存发起对账；首次读取前也允许刷新。
        boolean registered;
        synchronized (this) {
            registered = !closed && caches.get(cache.getKey()) == cache;
        }
        if (registered) {
            cache.requestRefresh(refreshExecutor);
        }
    }

    private void subscribe() {
        try {
            Subscription subscription;
            while ((subscription = nextSubscription()) != null) {
                listen(subscription);
                awaitRetry(subscription.revision());
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized Subscription nextSubscription() throws InterruptedException {
        while (!closed && caches.isEmpty()) {
            wait();
        }
        return closed ? null : new Subscription(revision, List.copyOf(caches.keySet()));
    }

    private void listen(Subscription subscription) {
        Jedis connection = new Jedis(new HostAndPort(properties.getHost(), properties.getPort()),
                DefaultJedisClientConfig.builder().serverDefaultProtocol().password(properties.getPassword())
                        .database(properties.getDb()).connectionTimeoutMillis(5000)
                        .blockingSocketTimeoutMillis(Math.max(600_000, properties.getMaxIdle() * 1000)).build());
        try (connection) {
            connection.getConnection().connect();
            synchronized (this) {
                if (closed || revision != subscription.revision()) {
                    return;
                }
                redisConnection = connection;
            }
            connection.subscribe(new JedisPubSub() {
                @Override
                public void onSubscribe(String channel, int subscribedChannels) {
                    // Redis 确认订阅后再对账，覆盖首次加载和重连期间遗漏的消息。
                    if (!refresh(subscription.revision(), channel)) {
                        unsubscribe();
                    }
                }

                @Override
                public void onMessage(String channel, String message) {
                    // 收到失效通知后异步刷新，不阻塞 Redis 订阅连接。
                    refresh(subscription.revision(), channel);
                }
            }, subscription.channels().toArray(String[]::new));
        } catch (Exception ex) {
            logDisconnect(subscription.revision(), ex);
        } finally {
            clearActive(connection);
        }
    }

    private boolean refresh(long expectedRevision, String channel) {
        // 旧订阅连接的回调不能刷新新一轮注册的缓存。
        RedisLocalCache<?> cache;
        synchronized (this) {
            if (closed || revision != expectedRevision) {
                return false;
            }
            cache = caches.get(channel);
        }
        // 队列满时提交线程可能执行刷新，不在订阅器锁内调用。
        if (cache != null) {
            cache.requestRefresh(refreshExecutor);
        }
        return true;
    }

    private synchronized void awaitRetry(long expectedRevision) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        while (!closed && revision == expectedRevision) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                return;
            }
            TimeUnit.NANOSECONDS.timedWait(this, remaining);
        }
    }

    private synchronized void logDisconnect(long expectedRevision, Exception ex) {
        if (!closed && revision == expectedRevision) {
            if (ex instanceof SocketTimeoutException || ex.getCause() instanceof SocketTimeoutException) {
                LOG.info("[ss-mountain-localcache] Redis subscription disconnected; retrying");
            } else {
                LOG.warn("[ss-mountain-localcache] Redis subscription disconnected; retrying", ex);
            }
        }
    }

    private synchronized void clearActive(Jedis connection) {
        if (redisConnection == connection) {
            redisConnection = null;
        }
    }

    private void disconnect() {
        if (redisConnection != null) {
            try {
                redisConnection.close();
            } catch (RuntimeException ex) {
                LOG.warn("[ss-mountain-localcache] Failed to close the Redis subscription", ex);
            }
        }
    }

    private record Subscription(long revision, List<String> channels) {
    }
}
