package com.sunnysuperman.mountain.cache.redis;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.sunnysuperman.mountain.cache.CacheExecutor;
import com.sunnysuperman.mountain.cache.CachePolicy;
import com.sunnysuperman.mountain.lang.utils.Num;

import redis.clients.jedis.ConnectionPool;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.SetParams;
import redis.clients.jedis.util.SafeEncoder;

public class RedisCacheExecutor implements CacheExecutor {
    private static final String INCREASE_IF_EXISTS = "local v=redis.call('exists', KEYS[1]);if(v==0) then return nil;else return redis.call('incrby', KEYS[1], ARGV[1]);end";

    private static final String INCREASE_FLOAT_IF_EXISTS = "local v=redis.call('exists', KEYS[1]);if(v==0) then return nil;else return redis.call('incrbyfloat', KEYS[1], ARGV[1]);end";

    protected ConnectionPool pool;

    public RedisCacheExecutor(ConnectionPool pool) {
        super();
        this.pool = pool;
    }

    @Override
    public byte[] find(String key, CachePolicy policy) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            return jedis.get(SafeEncoder.encode(key));
        }
    }

    @Override
    public Map<String, byte[]> findMany(List<String> keys, CachePolicy policy) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            byte[][] bkeys = new byte[keys.size()][0];
            int i = 0;
            for (String key : keys) {
                bkeys[i] = SafeEncoder.encode(key);
                i++;
            }
            List<byte[]> values = jedis.mget(bkeys);
            i = -1;
            Map<String, byte[]> kv = new HashMap<>();
            for (String key : keys) {
                i++;
                byte[] value = values.get(i);
                if (value == null) {
                    continue;
                }
                kv.put(key, value);
            }
            return kv;
        }
    }

    @Override
    public void save(String key, byte[] value, CachePolicy policy) {
        long expireIn = policy.getExpireIn();
        try (Jedis jedis = new Jedis(pool.getResource())) {
            jedis.set(SafeEncoder.encode(key), value, SetParams.setParams().ex(expireIn));
        }
    }

    @Override
    public void saveMany(Map<String, byte[]> items, CachePolicy policy) {
        long expireIn = policy.getExpireIn();
        try (Jedis jedis = new Jedis(pool.getResource())) {
            for (Entry<String, byte[]> item : items.entrySet()) {
                jedis.set(SafeEncoder.encode(item.getKey()), item.getValue(), SetParams.setParams().ex(expireIn));
            }
        }
    }

    @Override
    public void remove(String key) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            jedis.del(key);
        }
    }

    @Override
    public void removeMany(Collection<String> keys) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            jedis.del(keys.toArray(new String[keys.size()]));
        }
    }

    @Override
    public Long incrbyIfExists(String key, long num) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            Object result = jedis.eval(INCREASE_IF_EXISTS, Arrays.asList(key),
                    Collections.singletonList(String.valueOf(num)));
            return Num.parseLong(result);
        }
    }

    @Override
    public Double incrbyIfExists(String key, double num) {
        try (Jedis jedis = new Jedis(pool.getResource())) {
            Object result = jedis.eval(INCREASE_FLOAT_IF_EXISTS, Arrays.asList(key),
                    Collections.singletonList(String.valueOf(num)));
            return Num.parseDouble(result);
        }
    }

    public ConnectionPool getPool() {
        return pool;
    }
}
