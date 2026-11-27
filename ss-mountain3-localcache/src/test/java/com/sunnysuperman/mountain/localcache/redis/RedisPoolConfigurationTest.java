package com.sunnysuperman.mountain.localcache.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RedisPoolConfigurationTest {
    @TempDir
    Path directory;

    @Test
    void preservesPoolConfigurationWithoutOpeningConnections() {
        RedisLocalCacheProperties properties = new RedisLocalCacheProperties();
        properties.setHost("127.0.0.1");
        properties.setMinIdle(1);
        properties.setMaxIdle(2);
        properties.setMaxTotal(3);
        var connections = new RedisLocalCacheConnectionPool(properties);
        try (var pool = connections.getPool()) {
            assertSame(properties, connections.getProps());
            assertEquals(1, pool.getMinIdle());
            assertEquals(2, pool.getMaxIdle());
            assertEquals(3, pool.getMaxTotal());
            assertEquals(0, pool.getNumActive());
        }
    }

    @Test
    void defaultPoolCanBorrowConnectionAndRefreshAcrossVersionWrap() throws IOException, InterruptedException {
        int port;
        try (ServerSocket available = new ServerSocket(0)) {
            port = available.getLocalPort();
        }
        Process server = new ProcessBuilder(System.getProperty("mountain3.redis-server", "redis-server"), "--bind",
                "127.0.0.1", "--port", Integer.toString(port), "--save", "", "--appendonly", "no", "--dir",
                directory.toString()).redirectErrorStream(true).redirectOutput(directory.resolve("redis.log").toFile())
                        .start();
        try {
            boolean ready = false;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!ready && System.nanoTime() < deadline) {
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress("127.0.0.1", port), 100);
                    ready = true;
                } catch (IOException _) {
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(50));
                }
            }
            if (!ready) {
                throw new IllegalStateException("Redis test server did not start");
            }
            RedisLocalCacheProperties properties = new RedisLocalCacheProperties();
            properties.setHost("127.0.0.1");
            properties.setPort(port);
            RedisLocalCacheConnectionPool connections = new RedisLocalCacheConnectionPool(properties);
            try (var pool = connections.getPool()) {
                try (var jedis = connections.getConnection()) {
                    assertEquals("PONG", jedis.ping());
                    jedis.set("version-test_v", "10000000");
                    AtomicInteger loads = new AtomicInteger();
                    RedisLocalCache<String> cache = new RedisLocalCache<>("version-test",
                            () -> "value-" + loads.incrementAndGet(), connections);
                    assertEquals("value-1", cache.find());
                    cache.update();
                    assertEquals("0", jedis.get("version-test_v"));
                    cache.reload();
                    assertEquals("value-2", cache.find());
                    cache.update();
                    assertEquals("1", jedis.get("version-test_v"));
                    cache.reload();
                    assertEquals("value-3", cache.find());
                }
                assertEquals(0, pool.getNumActive());
            }
        } finally {
            server.destroy();
            if (!server.waitFor(5, TimeUnit.SECONDS)) {
                server.destroyForcibly();
            }
        }
    }
}
