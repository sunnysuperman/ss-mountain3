package com.sunnysuperman.mountain.cache.redis;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sunnysuperman.mountain.cache.CachePolicy;

class RedisConnectionMigrationTest {
    @TempDir
    Path directory;
    private Process server;
    private int port;

    @BeforeEach
    void startRedis() throws IOException {
        try (ServerSocket available = new ServerSocket(0)) {
            port = available.getLocalPort();
        }
        server = new ProcessBuilder(System.getProperty("mountain3.redis-server", "redis-server"), "--bind", "127.0.0.1",
                "--port", Integer.toString(port), "--save", "", "--appendonly", "no", "--dir", directory.toString())
                        .redirectErrorStream(true).redirectOutput(directory.resolve("redis.log").toFile()).start();
        await().atMost(Duration.ofSeconds(5)).until(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("127.0.0.1", port), 100);
                return true;
            } catch (IOException _) {
                return false;
            }
        });
    }

    @AfterEach
    void stopRedis() throws InterruptedException {
        if (server != null) {
            server.destroy();
            if (!server.waitFor(5, TimeUnit.SECONDS)) {
                server.destroyForcibly();
            }
        }
    }

    @Test
    void defaultPoolCanBorrowAndReturnConnection() {
        RedisProperties properties = new RedisProperties();
        properties.setHost("127.0.0.1");
        properties.setPort(port);
        try (var pool = RedisUtils.createPool(properties)) {
            RedisClient client = new RedisClient(pool);
            client.set("default-pool", "ok");
            assertEquals("ok", client.get("default-pool"));
            assertEquals(0, pool.getNumActive());
        }
    }

    @Test
    void preservesBinaryValuesExpiryAndConnectionReuse() {
        RedisProperties properties = new RedisProperties();
        properties.setHost("127.0.0.1");
        properties.setPort(port);
        properties.setMaxTotal(1);
        properties.setMaxIdle(1);
        try (var pool = RedisUtils.createPool(properties)) {
            RedisCacheExecutor cache = new RedisCacheExecutor(pool);
            CachePolicy policy = new CachePolicy().setExpireIn(60);
            byte[] value = "value".getBytes(StandardCharsets.UTF_8);
            cache.save("one", value, policy);
            cache.saveMany(Map.of("two", value), policy);
            assertArrayEquals(value, cache.find("one", policy));
            assertArrayEquals(value, cache.findMany(List.of("one", "missing"), policy).get("one"));
            RedisClient client = new RedisClient(pool);
            assertTrue(client.exists("one"));
            assertTrue(client.execute(jedis -> jedis.ttl("one")) > 0);
            assertEquals(0, pool.getNumActive());
            assertThrows(IllegalArgumentException.class, () -> client.execute(_ -> {
                throw new IllegalArgumentException("work failed");
            }));
            assertEquals(0, pool.getNumActive());
            assertTrue(client.del("one"));
            cache.removeMany(List.of("two"));
            assertNull(cache.find("two", policy));
        }
    }

    @Test
    void preservesCounterScriptAndCollectionOperations() {
        RedisProperties properties = new RedisProperties();
        properties.setHost("127.0.0.1");
        properties.setPort(port);
        properties.setMaxTotal(1);
        properties.setMaxIdle(1);
        try (var pool = RedisUtils.createPool(properties)) {
            RedisCacheExecutor cache = new RedisCacheExecutor(pool);
            RedisClient client = new RedisClient(pool);
            assertNull(cache.incrbyIfExists("absent", 1L));
            assertNull(cache.incrbyIfExists("absent-float", 0.5));
            client.set("counter", "1");
            assertEquals(3L, cache.incrbyIfExists("counter", 2L));
            client.set("fraction", "1");
            assertEquals(1.5, cache.incrbyIfExists("fraction", 0.5));
            cache.remove("counter");
            assertNull(client.get("counter"));
            assertEquals("1.5", client.get("fraction"));
            client.expire("fraction", 60);
            assertTrue(client.execute(jedis -> jedis.ttl("fraction")) > 0);
            assertEquals(7L, client.executeScript("return 7", null, null));
            assertEquals("value", client.executeScript("return ARGV[1]", List.of("key"), List.of("value")));
            assertEquals(2L, client.rpush("list", new String[] { "first", "second" }));
            assertEquals(2L, client.llen("list"));
            assertEquals("second", client.lindex("list", 1));
            assertEquals("first", client.lpop("list"));
            assertEquals(2L, client.sadd("set", new String[] { "first", "second" }));
            assertEquals(2L, client.scard("set"));
            assertTrue(client.srem("set", "first"));
            assertEquals("second", client.spop("set"));
            assertEquals(2L, client.del(new String[] { "fraction", "list" }));
            assertEquals("ready", new RedisClient(pool, false).execute(_ -> "ready"));
            assertEquals(0, pool.getNumActive());
        }
    }
}
