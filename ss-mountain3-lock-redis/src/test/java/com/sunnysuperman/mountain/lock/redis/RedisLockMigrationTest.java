package com.sunnysuperman.mountain.lock.redis;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sunnysuperman.mountain.boot.EnvHelper;

import redis.clients.jedis.Jedis;

@Timeout(30)
class RedisLockMigrationTest {
    private static final String KEY = "shared";

    private static final List<String> KEYS = List.of("first", "second");

    @TempDir
    Path directory;

    private RedisTestServer server;

    private RedisLockHelper first;

    private RedisLockHelper second;

    private Jedis inspector;

    private ExecutorService workers;

    @BeforeEach
    void startRedis() throws IOException {
        server = new RedisTestServer(directory);
        server.awaitReady();
        first = new RedisLockHelper(server.properties(), new EnvHelper());
        second = new RedisLockHelper(server.properties(), new EnvHelper());
        inspector = server.connect();
        workers = Executors.newCachedThreadPool();
    }

    @AfterEach
    void stopRedis() throws InterruptedException {
        try {
            if (workers != null) {
                workers.shutdownNow();
                assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
            }
        } finally {
            closeClients();
            if (server != null) {
                server.close();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1 })
    void usesTheDefaultFixedLeaseAndReleasesTheLock(int lease) {
        assertTrue(first.tryLock(KEY, () -> {
            assertTrue(inspector.pttl(KEY) > 299_000);
            assertTrue(inspector.pttl(KEY) <= 300_000);
            assertEquals(2, inspector.hlen(KEY));
        }, 0, lease, false));
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void reentersWithoutReturningTheOuterLockAndWithoutHoldingAPoolConnection() {
        assertTrue(first.tryLock(KEY, () -> {
            assertTrue(first.tryLock(KEY, () -> {
                assertEquals(3, inspector.hlen(KEY));
                assertFalse(second.tryLock(KEY, () -> {
                }, 0, 5, false));
            }, 0, 5, false));
            assertEquals(2, inspector.hlen(KEY));
            assertFalse(second.tryLock(KEY, () -> {
            }, 0, 5, false));
        }, 0, 5, false));
        assertFalse(inspector.exists(KEY));
        assertTrue(second.tryLock(KEY, () -> {
        }, 0, 5, false));
    }

    @Test
    void isolatesOwnersByBothClientAndThread() {
        assertTrue(first.tryLock(KEY, () -> {
            assertFalse(second.tryLock(KEY, () -> {
            }, 0, 5, false));
            Future<Boolean> otherThread = workers.submit(() -> first.tryLock(KEY, () -> {
            }, 0, 5, false));
            assertFalse(result(otherThread));
        }, 0, 5, false));
    }

    @Test
    void serializesRealRedisReadModifyWriteAcrossClientsAndThreads() {
        inspector.set("counter", "0");
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximum = new AtomicInteger();
        List<Future<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            RedisLockHelper helper = i % 2 == 0 ? first : second;
            tasks.add(workers.submit(() -> {
                awaitLatch(start);
                try (Jedis connection = server.connect()) {
                    for (int j = 0; j < 12; j++) {
                        if (!helper.tryLock(KEY, () -> increment(connection, active, maximum), 5, 5, false)) {
                            return false;
                        }
                    }
                }
                return true;
            }));
        }
        start.countDown();
        tasks.forEach(task -> assertTrue(result(task)));
        assertEquals(1, maximum.get());
        assertEquals("72", inspector.get("counter"));
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void reentersOverlappingSingleAndCombinedLocks() {
        assertTrue(first.tryLock(KEYS, () -> {
            assertTrue(first.tryLock(List.of("second", "third"), () -> {
                assertEquals(3, inspector.hlen("second"));
                assertTrue(first.tryLock("first", () -> {
                }, 0, 5, false));
                assertFalse(second.tryLock("third", () -> {
                }, 0, 5, false));
            }, 0, 5, false));
            assertFalse(inspector.exists("third"));
            assertEquals(2, inspector.hlen("second"));
        }, 0, 5, false));
        assertEquals(0, inspector.dbSize());
    }

    @Test
    void neverAcquiresPartialCombinedLocksAndDoesNotBypassContention() {
        AtomicInteger calls = new AtomicInteger();
        assertTrue(second.tryLock("second", () -> {
            assertFalse(first.tryLock(KEYS, calls::incrementAndGet, 0, 5, true));
            assertFalse(inspector.exists("first"));
            assertTrue(second.tryLock("first", () -> {
            }, 0, 5, false));
        }, 0, 5, false));
        assertEquals(0, calls.get());
    }

    @Test
    void handlesDuplicateKeysAsOneLock() {
        assertTrue(first.tryLock(List.of(KEY, KEY), () -> {
            assertEquals(2, inspector.hlen(KEY));
            assertTrue(first.tryLock(KEY, () -> assertEquals(3, inspector.hlen(KEY)), 0, 5, false));
        }, 0, 5, false));
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void acquiresCombinedLocksInOppositeOrderWithoutDeadlock() {
        CountDownLatch start = new CountDownLatch(1);
        Future<Boolean> forward = workers.submit(() -> acquireRepeatedly(first, KEYS, start));
        Future<Boolean> reverse = workers.submit(() -> acquireRepeatedly(second, KEYS.reversed(), start));
        start.countDown();
        assertTrue(result(forward));
        assertTrue(result(reverse));
        assertEquals(0, inspector.dbSize());
    }

    @Test
    void usesOneWaitBudgetForAllKeysAndReturnsFalseOnTimeout() {
        AtomicInteger calls = new AtomicInteger();
        assertTrue(second.tryLock(KEYS, () -> {
            long started = System.nanoTime();
            assertFalse(first.tryLock(KEYS.reversed(), calls::incrementAndGet, 1, 5, true));
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            assertTrue(elapsed >= 900, "The contender must actually wait");
            assertTrue(elapsed < 2000, "All keys share one wait budget");
        }, 0, 5, false));
        assertEquals(0, calls.get());
    }

    @Test
    void succeedsWhenTheOwnerReleasesBeforeTheWaitDeadline() {
        CountDownLatch acquired = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<Boolean> owner = workers.submit(() -> first.tryLock(KEY, () -> {
            acquired.countDown();
            awaitLatch(release);
        }, 0, 5, false));
        awaitLatch(acquired);
        Future<Boolean> contender = workers.submit(() -> second.tryLock(KEY, () -> {
        }, 2, 5, false));
        try {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(150));
            assertFalse(contender.isDone());
        } finally {
            release.countDown();
        }
        assertTrue(result(owner));
        assertTrue(result(contender));
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void interruptsWaitingWithoutUnlockingTheOwnerAndPreservesTheFlag(boolean ignoreError) {
        AtomicInteger calls = new AtomicInteger();
        assertTrue(first.tryLock(KEY, () -> {
            String owner = inspector.hget(KEY, "owner");
            AtomicReference<Thread> thread = new AtomicReference<>();
            Future<Boolean> contender = workers.submit(() -> {
                thread.set(Thread.currentThread());
                boolean locked = second.tryLock(KEY, calls::incrementAndGet, 10, 5, ignoreError);
                assertTrue(Thread.currentThread().isInterrupted());
                return locked;
            });
            await().atMost(Duration.ofSeconds(3))
                    .until(() -> thread.get() != null && thread.get().getState() == Thread.State.TIMED_WAITING);
            thread.get().interrupt();
            assertEquals(ignoreError, result(contender));
            assertEquals(owner, inspector.hget(KEY, "owner"));
        }, 0, 5, false));
        assertEquals(ignoreError ? 1 : 0, calls.get());
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void honorsAnExistingInterruptBeforeAcquiring(boolean ignoreError) {
        AtomicInteger calls = new AtomicInteger();
        Future<Boolean> task = workers.submit(() -> {
            Thread.currentThread().interrupt();
            boolean locked = first.tryLock(KEY, calls::incrementAndGet, 1, 5, ignoreError);
            assertTrue(Thread.currentThread().isInterrupted());
            return locked;
        });
        assertEquals(ignoreError, result(task));
        assertEquals(ignoreError ? 1 : 0, calls.get());
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void propagatesBusinessExceptionsAndReleasesEveryKey() {
        IllegalArgumentException failure = new IllegalArgumentException("work failed");
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> first.tryLock(KEYS, () -> {
            throw failure;
        }, 0, 5, true)));
        assertEquals(0, inspector.dbSize());
        assertTrue(second.tryLock(KEYS, () -> {
        }, 0, 5, false));
    }

    @Test
    void propagatesErrorsAndReleasesEveryKey() {
        AssertionError failure = new AssertionError("work failed");
        assertSame(failure, assertThrows(AssertionError.class, () -> first.tryLock(KEYS, () -> {
            throw failure;
        }, 0, 5, false)));
        assertEquals(0, inspector.dbSize());
    }

    @Test
    void expiresTheFixedLeaseAndNeverDeletesTheSuccessorsLock() {
        CountDownLatch releaseSuccessor = new CountDownLatch(1);
        AtomicReference<Future<Boolean>> successor = new AtomicReference<>();
        try {
            assertTrue(first.tryLock(KEY, () -> {
                await().atMost(Duration.ofSeconds(3)).until(() -> !inspector.exists(KEY));
                CountDownLatch acquired = new CountDownLatch(1);
                successor.set(workers.submit(() -> second.tryLock(KEY, () -> {
                    acquired.countDown();
                    awaitLatch(releaseSuccessor);
                }, 0, 5, false)));
                awaitLatch(acquired);
            }, 0, 1, false));
            assertTrue(inspector.exists(KEY));
        } finally {
            releaseSuccessor.countDown();
        }
        assertTrue(result(successor.get()));
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void rejectsAnOldTokenEvenWhenTheReplacementHasTheSameOwner() {
        assertTrue(first.tryLock(KEY, () -> {
            String owner = inspector.hget(KEY, "owner");
            inspector.del(KEY);
            inspector.hset(KEY, Map.of("owner", owner, "token:replacement", "1"));
            inspector.pexpire(KEY, 5000);
        }, 0, 5, false));
        assertEquals(2, inspector.hlen(KEY));
        assertEquals("1", inspector.hget(KEY, "token:replacement"));
    }

    @Test
    void releasesStillOwnedKeysWhenAnotherKeyExpires() {
        assertTrue(first.tryLock(KEYS, () -> {
            inspector.del("first");
            inspector.set("first", "replacement");
        }, 0, 5, false));
        assertEquals("replacement", inspector.get("first"));
        assertFalse(inspector.exists("second"));
    }

    @Test
    void keepsTheBusinessExceptionWhenReleasingAlsoFails() {
        IllegalStateException failure = new IllegalStateException("business failure");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> first.tryLock(KEY, () -> {
            inspector.del(KEY);
            throw failure;
        }, 0, 5, false)));
        assertEquals(0, failure.getSuppressed().length);
    }

    @Test
    void treatsRedisErrorsDifferentlyFromContentionAndNeverPartiallyWrites() {
        inspector.set("second", "wrong type");
        AtomicInteger calls = new AtomicInteger();
        assertFalse(first.tryLock(KEYS, calls::incrementAndGet, 0, 5, false));
        assertTrue(first.tryLock(KEYS, calls::incrementAndGet, 0, 5, true));
        assertEquals(1, calls.get());
        assertFalse(inspector.exists("first"));
        assertEquals("wrong type", inspector.get("second"));
    }

    @Test
    void closesTheClientAndOnlyBypassesAcquisitionErrorsWhenRequested() {
        first.close();
        AtomicInteger calls = new AtomicInteger();
        assertFalse(first.tryLock(KEY, calls::incrementAndGet, 0, 5, false));
        assertTrue(first.tryLock(KEY, calls::incrementAndGet, 0, 5, true));
        assertEquals(1, calls.get());
        assertFalse(inspector.exists(KEY));
    }

    @Test
    void reportsAReleaseConnectionFailureWithoutRunningWorkAgain() {
        AtomicInteger calls = new AtomicInteger();
        assertTrue(first.tryLock(KEY, () -> {
            calls.incrementAndGet();
            first.close();
        }, 0, 5, true));
        assertEquals(1, calls.get());
        assertTrue(inspector.exists(KEY));
    }

    @Test
    void preservesNamespaceAuthenticationDatabaseAndPoolConfiguration() {
        RedisLockProperties properties = server.properties();
        properties.setUseProfileAsNamespace(true);
        properties.setProfile("profile");
        properties.setUseAppNameAsNamespace(true);
        properties.setAppName("application");
        properties.setMinIdle(1);
        properties.setMaxWait(-1);
        EnvHelper env = new EnvHelper();
        RedisLockAutoConfiguration configuration = new RedisLockAutoConfiguration();
        assertEquals(8, configuration.lockProperties().getMaxTotal());
        try (RedisLockHelper helper = (RedisLockHelper) configuration.lockHelper(properties, env);
                Jedis otherDatabase = server.connect(0)) {
            assertTrue(helper.tryLock(KEY, () -> {
                assertTrue(inspector.exists("profile:application:" + KEY));
                assertFalse(inspector.exists(KEY));
                assertFalse(otherDatabase.exists("profile:application:" + KEY));
            }, 0, 5, false));
        }
    }

    @Test
    void resolvesNamespaceDefaultsFromTheEnvironment() {
        RedisLockProperties properties = server.properties();
        properties.setUseProfileAsNamespace(true);
        properties.setUseAppNameAsNamespace(true);
        EnvHelper env = new EnvHelper() {
            @Override
            public String getProfile() {
                return "environment";
            }

            @Override
            public String getApplicationName() {
                return "service";
            }
        };
        try (RedisLockHelper helper = new RedisLockHelper(properties, env)) {
            assertTrue(
                    helper.tryLock(KEY, () -> assertTrue(inspector.exists("environment:service:" + KEY)), 0, 5, false));
        }
    }

    @Test
    void releasesALockWhoseAcquisitionResponseArrivesAfterTheWaitDeadline() {
        AtomicInteger calls = new AtomicInteger();
        inspector.clientPause(1200);
        assertFalse(first.tryLock(KEY, calls::incrementAndGet, 1, 5, true));
        assertEquals(0, calls.get());
        assertFalse(inspector.exists(KEY));
        assertTrue(second.tryLock(KEY, calls::incrementAndGet, 0, 5, false));
        assertEquals(1, calls.get());
    }

    @Test
    void validatesAllKeysAndWorkBeforeAcquiringAnything() {
        Runnable work = () -> {
        };
        List<String> nullKey = Collections.singletonList(null);
        assertThrows(IllegalArgumentException.class, () -> first.tryLock((String) null, work, 0, 5, false));
        assertThrows(IllegalArgumentException.class, () -> first.tryLock("", work, 0, 5, false));
        assertThrows(IllegalArgumentException.class, () -> first.tryLock((List<String>) null, work, 0, 5, false));
        List<String> empty = List.of();
        assertThrows(IllegalArgumentException.class, () -> first.tryLock(empty, work, 0, 5, false));
        assertThrows(IllegalArgumentException.class, () -> first.tryLock(nullKey, work, 0, 5, false));
        List<String> emptyKey = List.of(KEY, "");
        assertThrows(IllegalArgumentException.class, () -> first.tryLock(emptyKey, work, 0, 5, false));
        assertThrows(NullPointerException.class, () -> first.tryLock(KEY, null, 0, 5, false));
        assertEquals(0, inspector.dbSize());
    }

    private void closeClients() {
        if (inspector != null) {
            inspector.close();
        }
        if (first != null) {
            first.close();
        }
        if (second != null) {
            second.close();
        }
    }

    private static void increment(Jedis connection, AtomicInteger active, AtomicInteger maximum) {
        maximum.accumulateAndGet(active.incrementAndGet(), Math::max);
        try {
            int value = Integer.parseInt(connection.get("counter"));
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(2));
            connection.set("counter", Integer.toString(value + 1));
        } finally {
            active.decrementAndGet();
        }
    }

    private static boolean acquireRepeatedly(RedisLockHelper helper, List<String> keys, CountDownLatch start) {
        awaitLatch(start);
        for (int i = 0; i < 12; i++) {
            if (!helper.tryLock(keys, () -> LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(2)), 5, 5, false)) {
                return false;
            }
        }
        return true;
    }

    private static void awaitLatch(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, TimeUnit.SECONDS), "Concurrent test did not make progress");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Concurrent test was interrupted", exception);
        }
    }

    private static boolean result(Future<Boolean> future) {
        try {
            return future.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError(exception);
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }
}
