package com.sunnysuperman.mountain.lock.redis;

import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisException;

final class RedisTestServer implements AutoCloseable {
    private final Process process;

    private final int port;

    private final String password = UUID.randomUUID().toString();

    RedisTestServer(Path directory) throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        process = new ProcessBuilder(System.getProperty("mountain3.redis-server", "redis-server"), "--bind",
                "127.0.0.1", "--port", Integer.toString(port), "--save", "", "--appendonly", "no", "--requirepass",
                password, "--dir", directory.toString()).redirectErrorStream(true)
                        .redirectOutput(directory.resolve("redis.log").toFile()).start();
    }

    @Override
    public void close() throws InterruptedException {
        process.destroy();
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Redis test process did not stop");
            }
        }
    }

    void awaitReady() {
        await().atMost(Duration.ofSeconds(15)).until(() -> {
            if (!process.isAlive()) {
                throw new IllegalStateException("Redis test process exited with code " + process.exitValue());
            }
            try (Jedis jedis = connect()) {
                return "PONG".equals(jedis.ping());
            } catch (JedisException _) {
                return false;
            }
        });
    }

    RedisLockProperties properties() {
        RedisLockProperties properties = new RedisLockProperties();
        properties.setHost("127.0.0.1");
        properties.setPort(port);
        properties.setPassword(password);
        properties.setDb(3);
        properties.setMinIdle(0);
        properties.setMaxIdle(1);
        properties.setMaxTotal(1);
        properties.setMaxWait(1);
        properties.setIdleTime(30);
        return properties;
    }

    Jedis connect() {
        return connect(3);
    }

    Jedis connect(int database) {
        return new Jedis(new HostAndPort("127.0.0.1", port), DefaultJedisClientConfig.builder().serverDefaultProtocol()
                .password(password).database(database).build());
    }
}
