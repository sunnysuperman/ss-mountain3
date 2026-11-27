package com.sunnysuperman.mountain.evt;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.mq.MQConstants;
import com.sunnysuperman.mountain.mq.MQException;
import com.sunnysuperman.mountain.mq.MessageListenerManager;

class EvtMQConsumerTest {
    @Test
    void registersEventMessageListenerBeforeContextRefreshedEvent() {
        AtomicBoolean checkedDuringRefresh = new AtomicBoolean();
        MessageListenerManager manager = new MessageListenerManager();
        EvtClassManager classes = new EvtClassManager(new EvtProperties(), new BootProperties()) {
            @Override
            public Set<Class<?>> getAll() {
                return Set.of(TestEvent.class);
            }
        };
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(MessageListenerManager.class, () -> manager);
            context.registerBean(EvtMQConsumer.class, () -> new EvtMQConsumer(null, classes, manager));
            context.addApplicationListener(event -> {
                if (event instanceof ContextRefreshedEvent) {
                    checkedDuringRefresh.set(manager.getNotUsedQueues().contains(MQConstants.DEFAULT_NAME));
                }
            });
            context.refresh();
            assertThrows(MQException.class,
                    () -> manager.registerListener(MQConstants.DEFAULT_NAME, "late", (_, _) -> true));
            assertTrue(manager.useListeners(MQConstants.DEFAULT_NAME).containsKey("testEvent"));
        }
        assertTrue(checkedDuringRefresh.get());
    }

    @EvtConf(name = "testEvent")
    public static class TestEvent extends Evt {
    }
}
