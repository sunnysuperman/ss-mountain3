package com.sunnysuperman.mountain.localcache.redis;

import java.time.Duration;

import org.apache.commons.pool2.impl.GenericObjectPoolConfig;

import redis.clients.jedis.Connection;
import redis.clients.jedis.ConnectionPool;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;

public class RedisLocalCacheConnectionPool {
    RedisLocalCacheProperties props;

    private ConnectionPool pool;

    private final RedisLocalCacheSubscriber subscriber;

    public RedisLocalCacheConnectionPool(RedisLocalCacheProperties props) {
        super();
        this.props = props;
        this.pool = createPool(props);
        this.subscriber = new RedisLocalCacheSubscriber(props);
    }

    public RedisLocalCacheProperties getProps() {
        return props;
    }

    public ConnectionPool getPool() {
        return pool;
    }

    public Jedis getConnection() {
        return new Jedis(pool.getResource());
    }

    RedisLocalCacheSubscriber getSubscriber() {
        return subscriber;
    }

    private static ConnectionPool createPool(RedisLocalCacheProperties p) {
        GenericObjectPoolConfig<Connection> config = new GenericObjectPoolConfig<>();
        config.setJmxEnabled(false);
        config.setMinIdle(p.getMinIdle());
        config.setMaxIdle(p.getMaxIdle());
        config.setMaxTotal(p.getMaxTotal());
        config.setMaxWait(Duration.ofSeconds(p.getMaxWait()));
        config.setMinEvictableIdleDuration(Duration.ofSeconds(p.getIdleTime()));
        return new ConnectionPool(new HostAndPort(p.getHost(), p.getPort()), DefaultJedisClientConfig.builder()
                .serverDefaultProtocol().password(p.getPassword()).database(p.getDb()).build(), config);
    }
}
