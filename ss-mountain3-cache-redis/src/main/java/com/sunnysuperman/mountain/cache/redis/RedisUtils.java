package com.sunnysuperman.mountain.cache.redis;

import java.time.Duration;

import org.apache.commons.pool2.impl.GenericObjectPoolConfig;

import redis.clients.jedis.Connection;
import redis.clients.jedis.ConnectionPool;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;

public class RedisUtils {
    private RedisUtils() {
    }

    public static ConnectionPool createPool(RedisProperties cfg) {
        GenericObjectPoolConfig<Connection> config = new GenericObjectPoolConfig<>();
        config.setJmxEnabled(false);
        config.setMinIdle(cfg.getMinIdle());
        config.setMaxIdle(cfg.getMaxIdle());
        config.setMaxTotal(cfg.getMaxTotal());
        config.setMaxWait(Duration.ofSeconds(cfg.getMaxWait()));
        config.setMinEvictableIdleDuration(Duration.ofSeconds(cfg.getIdleTime()));
        return new ConnectionPool(new HostAndPort(cfg.getHost(), cfg.getPort()), DefaultJedisClientConfig.builder()
                .serverDefaultProtocol().password(cfg.getPassword()).database(cfg.getDb()).build(), config);
    }
}
