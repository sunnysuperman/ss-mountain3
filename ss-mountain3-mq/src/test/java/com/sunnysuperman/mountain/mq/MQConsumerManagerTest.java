package com.sunnysuperman.mountain.mq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.boot.EnvHelper;

class MQConsumerManagerTest {
    @Test
    void developmentReadyEventReturnsWhileConsumerIsStillConnecting() throws InterruptedException {
        CountDownLatch connecting = new CountDownLatch(1);
        CountDownLatch finishConnecting = new CountDownLatch(1);
        CountDownLatch connected = new CountDownLatch(1);
        MessageListenerManager listeners = new MessageListenerManager();
        listeners.registerListener("orders", "created", (_, _) -> true);
        MQConsumer consumer = new StubConsumer(() -> {
            // 消费者启动前，监听器注册必须已结束。
            assertThrows(MQException.class, () -> listeners.registerListener("orders", "late", (_, _) -> true));
            assertTrue(listeners.useListeners("orders").containsKey("created"));
            connecting.countDown();
            awaitConnection(finishConnecting);
            connected.countDown();
        });

        try (var context = openContext(true, listeners, consumer)) {
            try {
                assertTimeoutPreemptively(Duration.ofSeconds(3), () -> publishReady(context));
                assertTrue(connecting.await(3, TimeUnit.SECONDS));
                assertTrue(connected.getCount() > 0);
            } finally {
                finishConnecting.countDown();
            }
            assertTrue(connected.await(3, TimeUnit.SECONDS));
        }
    }

    @Test
    void nonDevelopmentConsumerFailurePropagatesThroughReadyEvent() {
        MQException failure = new MQException("Broker unavailable");
        MQConsumer consumer = new StubConsumer(() -> {
            throw failure;
        });
        try (var context = openContext(false, new MessageListenerManager(), consumer)) {
            assertSame(failure, assertThrows(MQException.class, () -> publishReady(context)));
        }
    }

    @Test
    void startsConsumerOnlyForItsOwnFirstReadyEvent() {
        AtomicInteger starts = new AtomicInteger();
        MQConsumer consumer = new StubConsumer(starts::incrementAndGet);
        try (var context = openContext(false, new MessageListenerManager(), consumer);
                var otherContext = new AnnotationConfigApplicationContext()) {
            context.publishEvent(new ApplicationReadyEvent(new SpringApplication(MQConsumerManagerTest.class),
                    new String[0], otherContext, Duration.ZERO));
            publishReady(context);
            publishReady(context);
            assertEquals(1, starts.get());
        }
    }

    private static AnnotationConfigApplicationContext openContext(boolean development, MessageListenerManager listeners,
            MQConsumer consumer) {
        BootProperties props = new BootProperties();
        props.setDevelopment(development);
        var context = new AnnotationConfigApplicationContext();
        context.registerBean(BootProperties.class, () -> props);
        context.registerBean(EnvHelper.class);
        context.registerBean(MessageListenerManager.class, () -> listeners);
        context.registerBean(MQConsumer.class, () -> consumer);
        context.registerBean(MQConsumerManager.class);
        context.refresh();
        return context;
    }

    private static void publishReady(AnnotationConfigApplicationContext context) {
        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(MQConsumerManagerTest.class),
                new String[0], context, Duration.ZERO));
    }

    private static void awaitConnection(CountDownLatch ready) {
        try {
            assertTrue(ready.await(8, TimeUnit.SECONDS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while simulating broker connection", ex);
        }
    }

    private record StubConsumer(Runnable startup) implements MQConsumer {
        @Override
        public void start() {
            startup.run();
        }

        @Override
        public void shutdown() {
            // 本测试夹具不建立 Broker 连接。
        }
    }
}
