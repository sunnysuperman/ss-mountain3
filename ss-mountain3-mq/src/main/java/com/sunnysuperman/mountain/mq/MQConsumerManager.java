package com.sunnysuperman.mountain.mq;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Str;

import jakarta.annotation.PreDestroy;

public class MQConsumerManager {
    private static final Logger LOG = LoggerFactory.getLogger(MQConsumerManager.class);

    private final MessageListenerManager listenerManager;

    private final ApplicationContext applicationContext;

    private final Object lifecycleMonitor = new Object();

    private final AtomicBoolean startupScheduled = new AtomicBoolean();

    private volatile boolean stopping;

    public MQConsumerManager(MessageListenerManager listenerManager, ApplicationContext applicationContext) {
        super();
        this.listenerManager = listenerManager;
        this.applicationContext = applicationContext;
    }

    @PreDestroy
    public void shutdown() {
        stopping = true;
        synchronized (lifecycleMonitor) {
            // 等正在启动的消费者返回，再关闭客户端，避免关闭后仍建立连接。
            for (MQConsumer consumer : applicationContext.getBeansOfType(MQConsumer.class).values()) {
                consumer.shutdown();
            }
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void onReady(ApplicationReadyEvent e) {
        if (e.getApplicationContext() != applicationContext || stopping
                || !startupScheduled.compareAndSet(false, true)) {
            return;
        }
        Collection<MQConsumer> consumers = applicationContext.getBeansOfType(MQConsumer.class).values();
        if (!consumers.isEmpty() && applicationContext.getBean(EnvHelper.class).isDevelopment()) {
            // 开发环境把消费者连接移到后台，避免阻塞就绪事件。
            Thread.ofPlatform().daemon(true).name("mq-consumer-startup")
                    .start(() -> startDevelopmentConsumers(consumers));
            return;
        }
        startConsumers(consumers);
    }

    private void startDevelopmentConsumers(Collection<MQConsumer> consumers) {
        synchronized (lifecycleMonitor) {
            try {
                startConsumers(consumers);
            } catch (RuntimeException ex) {
                LOG.error("[ss-mountain-mq] Failed to start consumers in development mode", ex);
            }
        }
    }

    private void startConsumers(Collection<MQConsumer> consumers) {
        if (stopping) {
            return;
        }
        for (MQConsumer consumer : consumers) {
            if (stopping) {
                return;
            }
            consumer.start();
        }
        if (stopping) {
            return;
        }
        // 判断是否所有消息监听器都绑定到消息列队
        Set<String> notUsedQueues = listenerManager.getNotUsedQueues();
        if (!notUsedQueues.isEmpty()) {
            throw new MQException("No consumer found for queue [" + Str.join(notUsedQueues)
                    + "], consider registering message listener or adding mq dependency to class path");
        }
        LOG.info(">>>[ss-mountain-mq] Initialized {} consumers", consumers.size());
    }
}
