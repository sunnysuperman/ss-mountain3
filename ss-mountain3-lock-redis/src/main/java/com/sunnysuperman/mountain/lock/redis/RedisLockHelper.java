package com.sunnysuperman.mountain.lock.redis;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.lock.LockHelper;

import redis.clients.jedis.Connection;
import redis.clients.jedis.ConnectionPool;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisException;

public class RedisLockHelper implements LockHelper, AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(RedisLockHelper.class);

    private static final long POLL_MILLIS = 50;

    private static final String TOKEN_FIELD_PREFIX = "token:";

    private static final String ACQUIRE = """
            for _, key in ipairs(KEYS) do
              if redis.call('exists', key) == 1 and redis.call('hget', key, 'owner') ~= ARGV[1] then
                return math.max(1, redis.call('pttl', key))
              end
            end
            for _, key in ipairs(KEYS) do
              redis.call('hset', key, 'owner', ARGV[1], ARGV[2], '1')
              redis.call('pexpire', key, ARGV[3])
            end
            return 0
            """;

    private static final String RELEASE = """
            local lost = 0
            for _, key in ipairs(KEYS) do
              if redis.call('type', key).ok ~= 'hash'
                  or redis.call('hget', key, 'owner') ~= ARGV[1]
                  or redis.call('hexists', key, ARGV[2]) == 0 then
                lost = 1
              else
                redis.call('hdel', key, ARGV[2])
                if redis.call('hlen', key) == 1 then
                  redis.call('del', key)
                else
                  redis.call('pexpire', key, ARGV[3])
                end
              end
            end
            return lost
            """;

    private final ConnectionPool pool;

    private final Duration poolMaxWait;

    private final String keyPrefix;

    private final String clientIdPrefix = UUID.randomUUID().toString() + ":";

    public RedisLockHelper(RedisLockProperties properties, EnvHelper envHelper) {
        poolMaxWait = Duration.ofSeconds(properties.getMaxWait());
        GenericObjectPoolConfig<Connection> config = new GenericObjectPoolConfig<>();
        config.setJmxEnabled(false);
        config.setMinIdle(properties.getMinIdle());
        config.setMaxIdle(properties.getMaxIdle());
        config.setMaxTotal(properties.getMaxTotal());
        config.setMaxWait(poolMaxWait);
        config.setMinEvictableIdleDuration(Duration.ofSeconds(properties.getIdleTime()));
        pool = new ConnectionPool(new HostAndPort(properties.getHost(), properties.getPort()),
                DefaultJedisClientConfig.builder().serverDefaultProtocol().password(properties.getPassword())
                        .database(properties.getDb()).build(),
                config);
        keyPrefix = getPrefix(properties, envHelper);
        LOG.info(">>>[ss-mountain-lock-redis] Initialized Redis locks with key prefix '{}' and client prefix '{}'",
                keyPrefix, clientIdPrefix);
    }

    @Override
    public boolean tryLock(List<String> keys, Runnable work, int timeout, int leaseTime, boolean ignoreLockError) {
        if (keys == null || keys.isEmpty()) {
            throw new IllegalArgumentException("keys");
        }
        List<String> wrappedKeys = keys.stream().map(this::wrapKey).distinct().toList();
        long leaseMillis = TimeUnit.SECONDS.toMillis(leaseTime > 0 ? leaseTime : getDefaultLeaseTime());
        LockAttempt attempt = new LockAttempt(wrappedKeys, clientIdPrefix + Thread.currentThread().threadId(),
                TOKEN_FIELD_PREFIX + UUID.randomUUID(), leaseMillis);
        boolean acquired;
        try {
            acquired = acquire(attempt, timeout);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return runWithoutLock(work, ignoreLockError);
        } catch (RuntimeException exception) {
            LOG.error("[ss-mountain-lock-redis] Failed to get lock", exception);
            return runWithoutLock(work, ignoreLockError);
        }
        if (!acquired) {
            return false;
        }
        return runWithLock(attempt, work);
    }

    @Override
    public boolean tryLock(String key, Runnable work, int timeout, int leaseTime, boolean ignoreLockError) {
        if (key == null) {
            throw new IllegalArgumentException("key is empty");
        }
        return tryLock(List.of(key), work, timeout, leaseTime, ignoreLockError);
    }

    @Override
    public void close() {
        pool.close();
    }

    protected int getDefaultLeaseTime() {
        return 300;
    }

    private boolean acquire(LockAttempt attempt, int timeout) throws InterruptedException {
        long started = System.nanoTime();
        long budget = TimeUnit.SECONDS.toNanos(Math.max(0, timeout));
        long remaining = budget;
        do {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Interrupted while waiting for Redis lock");
            }
            long blockedMillis = evaluate(ACQUIRE, attempt, Duration.ofNanos(remaining));
            if (blockedMillis == 0) {
                if (budget > 0 && System.nanoTime() - started >= budget) {
                    release(attempt);
                    return false;
                }
                return true;
            }
            remaining = budget - (System.nanoTime() - started);
            if (remaining <= 0) {
                return false;
            }
            TimeUnit.NANOSECONDS
                    .sleep(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(Math.min(POLL_MILLIS, blockedMillis))));
            remaining = budget - (System.nanoTime() - started);
        } while (remaining > 0);
        return false;
    }

    private long evaluate(String script, LockAttempt attempt, Duration maxWait) throws InterruptedException {
        Connection connection = borrow(maxWait);
        connection.setHandlingPool(pool);
        try (Jedis jedis = new Jedis(connection)) {
            return (Long) jedis.eval(script, attempt.keys(), attempt.arguments());
        }
    }

    private Connection borrow(Duration maxWait) throws InterruptedException {
        try {
            Duration boundedWait = poolMaxWait.isNegative() || maxWait.compareTo(poolMaxWait) < 0 ? maxWait
                    : poolMaxWait;
            return pool.borrowObject(boundedWait);
        } catch (InterruptedException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new JedisException("Failed to borrow Redis lock connection", exception);
        }
    }

    private boolean runWithLock(LockAttempt attempt, Runnable work) {
        try (var _ = new HeldLock(attempt)) {
            work.run();
            return true;
        }
    }

    private void release(LockAttempt attempt) {
        try {
            if (evaluate(RELEASE, attempt, poolMaxWait) != 0) {
                throw new IllegalMonitorStateException("Redis lock lease expired or ownership was lost");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.error("[ss-mountain-lock-redis] Interrupted while releasing Redis lock for keys {}", attempt.keys(),
                    exception);
        } catch (Exception exception) {
            LOG.error("[ss-mountain-lock-redis] Failed to release Redis lock for keys {}", attempt.keys(), exception);
        }
    }

    private boolean runWithoutLock(Runnable work, boolean ignoreLockError) {
        if (!ignoreLockError) {
            return false;
        }
        work.run();
        return true;
    }

    private String wrapKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("key is empty");
        }
        return keyPrefix == null ? key : keyPrefix + key;
    }

    private String getPrefix(RedisLockProperties properties, EnvHelper envHelper) {
        StringBuilder prefix = new StringBuilder();
        if (properties.isUseProfileAsNamespace()) {
            String profile = properties.getProfile();
            prefix.append(Str.isEmpty(profile) ? envHelper.getProfile() : profile).append(':');
        }
        if (properties.isUseAppNameAsNamespace()) {
            String appName = properties.getAppName();
            prefix.append(Str.isEmpty(appName) ? envHelper.getApplicationName() : appName).append(':');
        }
        return Str.emptyToNull(prefix.toString());
    }

    private record LockAttempt(List<String> keys, String owner, String token, long leaseMillis) {
        private List<String> arguments() {
            return List.of(owner, token, Long.toString(leaseMillis));
        }
    }

    private final class HeldLock implements AutoCloseable {
        private final LockAttempt attempt;

        private HeldLock(LockAttempt attempt) {
            this.attempt = attempt;
        }

        @Override
        public void close() {
            release(attempt);
        }
    }
}
