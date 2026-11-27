package com.sunnysuperman.mountain.cache.redis;

import java.util.Collections;
import java.util.List;

import redis.clients.jedis.ConnectionPool;
import redis.clients.jedis.Jedis;

public class RedisClient {
    private ConnectionPool pool;

    public RedisClient(ConnectionPool pool, boolean testOnStart) {
        this.pool = pool;
        if (testOnStart) {
            execute(new TestRedisWork());
        }
    }

    public RedisClient(ConnectionPool pool) {
        this(pool, true);
    }

    public <T> T execute(RedisWork<T> work) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return work.run(jedis);
        }
    }

    public Object executeScript(String script, List<String> keys, List<String> args) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.eval(script, keys != null ? keys : Collections.emptyList(),
                    args != null ? args : Collections.emptyList());
        }
    }

    public void expire(String key, long seconds) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            jedis.expire(key, seconds);
        }
    }

    public boolean exists(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.exists(key);
        }
    }

    public boolean del(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.del(key) > 0;
        }
    }

    public long del(String[] keys) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.del(keys);
        }
    }

    public void set(String key, String value) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            jedis.set(key, value);
        }
    }

    public String get(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.get(key);
        }
    }

    public String lpop(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.lpop(key);
        }
    }

    public long llen(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.llen(key);
        }
    }

    public String lindex(String key, long index) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.lindex(key, index);
        }
    }

    public long rpush(String key, String[] values) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.rpush(key, values);
        }
    }

    public long scard(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.scard(key);
        }
    }

    public long sadd(String key, String[] values) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.sadd(key, values);
        }
    }

    public boolean srem(String key, String value) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.srem(key, value) > 0;
        }
    }

    public String spop(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.spop(key);
        }
    }

    public interface RedisWork<T> {
        T run(Jedis jedis);
    }

    private static class TestRedisWork implements RedisWork<Void> {
        @Override
        public Void run(Jedis jedis) {
            jedis.expire("0", 1L);
            return null;
        }
    }
}
