package com.sunnysuperman.mountain.mq;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ReflectionUtils;

import com.sunnysuperman.mountain.lang.utils.Str;

public class MessageListenerManager implements BeanPostProcessor, SmartInitializingSingleton {
    private static final Logger LOG = LoggerFactory.getLogger(MessageListenerManager.class);

    private final Map<String, Map<String, MsgListener>> listenerMap = new HashMap<>();

    private boolean initialized;

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        Class<?> targetClass = AopUtils.getTargetClass(bean);
        Map<Method, MessageListener> methods = MethodIntrospector.selectMethods(targetClass,
                (MethodIntrospector.MetadataLookup<MessageListener>) method -> AnnotatedElementUtils
                        .findMergedAnnotation(method, MessageListener.class));
        for (Map.Entry<Method, MessageListener> entry : methods.entrySet()) {
            Method method = entry.getKey();
            try {
                registerListener(bean, method, entry.getValue());
            } catch (MQException ex) {
                throw new MQException(ex.getMessage() + " at " + method, ex.getCause());
            }
        }
        return bean;
    }

    @Override
    public synchronized void afterSingletonsInstantiated() {
        initialized = true;
        if (LOG.isInfoEnabled()) {
            LOG.info(">>>[ss-mountain-mq] Registered message listeners: {}",
                    listenerMap.entrySet().stream().map(e -> Map.entry(e.getKey(), e.getValue().keySet())).toList());
        }
    }

    public synchronized Map<String, MsgListener> useListeners(String queueName) {
        return listenerMap.remove(queueName);
    }

    public void registerListener(String queue, String tag, MsgListener listener) throws MQException {
        doRegisterListener(queue, tag, listener);
    }

    public synchronized Set<String> getNotUsedQueues() {
        return Set.copyOf(listenerMap.keySet());
    }

    private void registerListener(Object bean, Method method, MessageListener cfg) throws MQException {
        Class<?>[] parameters = method.getParameterTypes();
        if (parameters.length > 1) {
            throw new MQException("Message listener method should accept one parameter at most");
        }
        if (method.getReturnType() != boolean.class && method.getReturnType() != void.class) {
            throw new MQException("Message listener method should return boolean or void");
        }
        Method invocable;
        try {
            invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        } catch (IllegalStateException ex) {
            throw new MQException("Message listener method must be invocable through the bean proxy", ex);
        }
        ReflectionUtils.makeAccessible(invocable);
        doRegisterListener(cfg.queue(), cfg.tag(),
                new TheMQConsumeListener(bean, invocable, parameters.length > 0 ? parameters[0] : null));
    }

    private synchronized void doRegisterListener(String queue, String tag, MsgListener listener) throws MQException {
        if (initialized) {
            throw new MQException("Could not register listener after message listener manager initialized.");
        }
        if (Str.isEmpty(queue)) {
            throw new MQException("Message queue is empty");
        }
        if (Str.isEmpty(tag)) {
            throw new MQException("Message tag is empty");
        }
        Map<String, MsgListener> listenersByTag = listenerMap.computeIfAbsent(queue, _ -> new HashMap<>());
        if (listenersByTag.putIfAbsent(tag, listener) != null) {
            throw new MQException("Duplicate message tag '" + tag + "'");
        }
    }

    private static class TheMQConsumeListener extends TypedMsgListener {
        Object bean;
        Method method;
        Class<?> msgType;

        public TheMQConsumeListener(Object bean, Method method, Class<?> msgType) {
            super();
            this.bean = bean;
            this.method = method;
            this.msgType = msgType;
        }

        @Override
        protected Class<?> castType() {
            return msgType;
        }

        @Override
        protected boolean onCastMessage(Object msg, Properties headers) {
            Object result;
            try {
                if (msgType == null) {
                    result = method.invoke(bean);
                } else {
                    result = method.invoke(bean, msg);
                }
            } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
                throw new MQException(e);
            }
            return !Objects.equals(result, Boolean.FALSE);
        }
    }
}
