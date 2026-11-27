package com.sunnysuperman.mountain.evt;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.aop.support.AopUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ReflectionUtils;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

public class EvtListenerManager implements BeanPostProcessor, SmartInitializingSingleton {
    private static final Comparator<Listener> LISTENER_ORDER = Comparator.comparingInt(Listener::getOrder);

    private final Map<Class<? extends Evt>, List<Listener>> registrations = new HashMap<>();
    private final CountDownLatch initialized = new CountDownLatch(1);
    private final AtomicReference<Map<Class<? extends Evt>, List<Listener>>> listenerMap = new AtomicReference<>();

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        Class<?> targetClass = AopUtils.getTargetClass(bean);
        Map<Method, EvtListener> methods = MethodIntrospector.selectMethods(targetClass,
                (MethodIntrospector.MetadataLookup<EvtListener>) method -> AnnotatedElementUtils
                        .findMergedAnnotation(method, EvtListener.class));
        for (Map.Entry<Method, EvtListener> entry : methods.entrySet()) {
            registerListener(bean, entry.getKey(), entry.getValue());
        }
        return bean;
    }

    @Override
    public synchronized void afterSingletonsInstantiated() {
        if (listenerMap.get() != null) {
            return;
        }
        Map<Class<? extends Evt>, List<Listener>> snapshot = new HashMap<>();
        registrations.forEach(
                (eventType, listeners) -> snapshot.put(eventType, listeners.stream().sorted(LISTENER_ORDER).toList()));
        listenerMap.set(Map.copyOf(snapshot));
        initialized.countDown();
    }

    public List<Listener> getListeners(Class<? extends Evt> evtClass) throws EvtException {
        Map<Class<? extends Evt>, List<Listener>> snapshot = listenerMap.get();
        if (snapshot == null) {
            try {
                if (!initialized.await(10, TimeUnit.SECONDS)) {
                    throw new EvtException("未初始化事件监听者");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new EvtException("等待事件监听者初始化时被中断", ex);
            }
            snapshot = listenerMap.get();
        }
        List<Listener> listeners = snapshot.get(evtClass);
        if (listeners == null) {
            throw new EvtException("未找到事件监听者: " + evtClass);
        }
        return listeners;
    }

    private synchronized void registerListener(Object bean, Method method, EvtListener annotation) {
        if (listenerMap.get() != null) {
            throw new UnexpectedException("初始化之后不能再添加事件监听器");
        }
        if (!Modifier.isPublic(method.getModifiers())) {
            throw new UnexpectedException("事件监听方法需要为public");
        }
        if (method.getParameterCount() != 1 || !Evt.class.isAssignableFrom(method.getParameterTypes()[0])) {
            throw new UnexpectedException("事件监听方法需要添加事件入参");
        }
        if (method.getReturnType() != boolean.class && method.getReturnType() != void.class) {
            throw new UnexpectedException("事件监听方法需返回boolean|void类型");
        }
        Method invocable;
        try {
            invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        } catch (IllegalStateException ex) {
            throw new UnexpectedException("事件监听方法必须通过代理对象可调用: " + method, ex);
        }
        ReflectionUtils.makeAccessible(invocable);
        Class<?> parameterType = method.getParameterTypes()[0];
        Class<? extends Evt>[] configuredTypes = annotation.value();
        if (configuredTypes.length == 0) {
            @SuppressWarnings("unchecked")
            Class<? extends Evt> eventType = (Class<? extends Evt>) parameterType;
            addListener(eventType, new Listener(bean, invocable, annotation.order()));
            return;
        }
        Listener listener = new Listener(bean, invocable, annotation.order());
        LinkedHashSet<Class<? extends Evt>> eventTypes = new LinkedHashSet<>(List.of(configuredTypes));
        for (Class<? extends Evt> eventType : eventTypes) {
            if (!parameterType.isAssignableFrom(eventType)) {
                throw new UnexpectedException("事件监听方法入参与事件类型不兼容: " + method + " / " + eventType);
            }
        }
        for (Class<? extends Evt> eventType : eventTypes) {
            addListener(eventType, listener);
        }
    }

    private void addListener(Class<? extends Evt> eventType, Listener listener) {
        registrations.computeIfAbsent(eventType, _ -> new ArrayList<>(1)).add(listener);
    }

    public static class Listener {
        private final Object bean;
        private final Method method;
        private final int order;

        public Listener(Object bean, Method method, int order) {
            this.bean = bean;
            this.method = method;
            this.order = order;
        }

        public boolean consume(Evt evt) {
            try {
                Object result = method.invoke(bean, evt);
                return !Objects.equals(result, Boolean.FALSE);
            } catch (InvocationTargetException ex) {
                throw new EvtException(evt, ex.getTargetException());
            } catch (IllegalAccessException | IllegalArgumentException ex) {
                throw new EvtException(evt, ex);
            }
        }

        private int getOrder() {
            return order;
        }
    }
}
