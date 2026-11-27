package com.sunnysuperman.mountain.mq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

class MessageListenerManagerTest {
    @Test
    void bindsListenersBeforeContextRefreshedEvent() {
        AtomicBoolean checkedDuringRefresh = new AtomicBoolean();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(MessageListenerManager.class);
            context.registerBean(Handler.class);
            context.addApplicationListener(event -> {
                if (event instanceof ContextRefreshedEvent) {
                    MessageListenerManager manager = context.getBean(MessageListenerManager.class);
                    checkedDuringRefresh.set(manager.getNotUsedQueues().contains("orders"));
                }
            });
            context.refresh();
            MessageListenerManager manager = context.getBean(MessageListenerManager.class);
            assertThrows(MQException.class, () -> manager.registerListener("orders", "late", (_, _) -> true));
        }
        assertTrue(checkedDuringRefresh.get());
    }

    @Test
    void invokesListenerThroughJdkProxy() {
        MessageListenerManager manager = new MessageListenerManager();
        Handler target = new Handler();
        ProxyFactory factory = new ProxyFactory(target);
        factory.setInterfaces(HandlerApi.class);

        manager.postProcessAfterInitialization(factory.getProxy(), "handler");
        manager.afterSingletonsInstantiated();

        Map<String, MsgListener> listeners = manager.useListeners("orders");
        assertEquals(1, listeners.size());
        assertTrue(listeners.get("created").onMessage("hello".getBytes(StandardCharsets.UTF_8), new Properties()));
        assertEquals("hello", target.message);
    }

    public interface HandlerApi {
        void onMessage(String message);
    }

    public static class Handler implements HandlerApi {
        private String message;

        @Override
        @MessageListener(queue = "orders", tag = "created")
        public void onMessage(String message) {
            this.message = message;
        }
    }
}
