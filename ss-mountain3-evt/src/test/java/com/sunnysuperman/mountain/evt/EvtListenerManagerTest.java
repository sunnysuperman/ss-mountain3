package com.sunnysuperman.mountain.evt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

class EvtListenerManagerTest {
    @Test
    void registersJdkProxyTargetMethodOnce() {
        EvtListenerManager manager = new EvtListenerManager();
        Handler target = new Handler();
        ProxyFactory factory = new ProxyFactory(target);
        factory.setInterfaces(HandlerApi.class);
        Object proxy = factory.getProxy();

        manager.postProcessAfterInitialization(proxy, "handler");
        manager.afterSingletonsInstantiated();

        List<EvtListenerManager.Listener> listeners = manager.getListeners(FirstEvent.class);
        assertEquals(1, listeners.size());
        assertTrue(listeners.getFirst().consume(new FirstEvent()));
        assertEquals(1, target.calls);
        assertThrows(UnsupportedOperationException.class, listeners::clear);
    }

    @Test
    void registersClassProxyTargetMethod() {
        EvtListenerManager manager = new EvtListenerManager();
        ProxyFactory factory = new ProxyFactory(new Handler());
        factory.setProxyTargetClass(true);

        manager.postProcessAfterInitialization(factory.getProxy(), "handler");
        manager.afterSingletonsInstantiated();

        assertEquals(1, manager.getListeners(FirstEvent.class).size());
        assertTrue(manager.getListeners(FirstEvent.class).getFirst().consume(new FirstEvent()));
    }

    @Test
    void rejectsIncompatibleExplicitEventType() {
        EvtListenerManager manager = new EvtListenerManager();
        InvalidHandler handler = new InvalidHandler();
        assertThrows(UnexpectedException.class,
                () -> manager.postProcessAfterInitialization(handler, "invalidHandler"));
    }

    @Test
    void sortsListenersWhenInitializationFinishes() {
        EvtListenerManager manager = new EvtListenerManager();
        List<Integer> calls = new ArrayList<>();
        manager.postProcessAfterInitialization(new SecondOrderedHandler(calls), "second");
        manager.postProcessAfterInitialization(new FirstOrderedHandler(calls), "first");
        manager.afterSingletonsInstantiated();

        manager.getListeners(FirstEvent.class).forEach(listener -> listener.consume(new FirstEvent()));
        assertEquals(List.of(1, 2), calls);
    }

    @Test
    void bindsListenersBeforeContextRefreshedEvent() {
        AtomicBoolean checkedDuringRefresh = new AtomicBoolean();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(EvtListenerManager.class);
            context.registerBean(Handler.class);
            context.addApplicationListener(event -> {
                if (event instanceof ContextRefreshedEvent) {
                    checkedDuringRefresh
                            .set(context.getBean(EvtListenerManager.class).getListeners(FirstEvent.class).size() == 1);
                }
            });
            context.refresh();
        }
        assertTrue(checkedDuringRefresh.get());
    }

    public interface HandlerApi {
        void onEvent(FirstEvent event);
    }

    public static class FirstEvent extends Evt {
    }

    public static class OtherEvent extends Evt {
    }

    public static class Handler implements HandlerApi {
        int calls;

        @Override
        @EvtListener
        public void onEvent(FirstEvent event) {
            calls++;
        }
    }

    public static class InvalidHandler {
        @EvtListener(OtherEvent.class)
        public void onEvent(FirstEvent event) {
            // The listener must be rejected during registration.
        }
    }

    public static class FirstOrderedHandler {
        private final List<Integer> calls;

        public FirstOrderedHandler(List<Integer> calls) {
            this.calls = calls;
        }

        @EvtListener(order = 1)
        public void onEvent(FirstEvent event) {
            calls.add(1);
        }
    }

    public static class SecondOrderedHandler {
        private final List<Integer> calls;

        public SecondOrderedHandler(List<Integer> calls) {
            this.calls = calls;
        }

        @EvtListener(order = 2)
        public void onEvent(FirstEvent event) {
            calls.add(2);
        }
    }
}
