package com.sunnysuperman.mountain.mq.rocketmq4;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

import org.apache.rocketmq.acl.common.AclClientRPCHook;
import org.apache.rocketmq.acl.common.SessionCredentials;
import org.apache.rocketmq.client.AccessChannel;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.remoting.protocol.heartbeat.MessageModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.ProcessUtil;
import com.sunnysuperman.mountain.lang.utils.Retryer;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.mq.MQConsumer;
import com.sunnysuperman.mountain.mq.MQException;
import com.sunnysuperman.mountain.mq.MessageKey;
import com.sunnysuperman.mountain.mq.MessageListenerManager;
import com.sunnysuperman.mountain.mq.MsgListener;

import jakarta.annotation.Resource;

public class RocketMQ4Consumer implements MQConsumer {
    private static final Logger LOG = LoggerFactory.getLogger(RocketMQ4Consumer.class);

    @Resource
    private EnvHelper envHelper;

    @Resource
    private MessageListenerManager listenerManager;

    private final RocketMQ4ConsumerProperties props;

    private DefaultMQPushConsumer consumer;

    private volatile boolean available = true;

    public RocketMQ4Consumer(RocketMQ4ConsumerProperties props) {
        props.validate();
        this.props = props;
    }

    @Override
    public synchronized void start() {
        if (!available) {
            throw new MQException("Consumer is unavailable currently");
        }
        if (consumer != null) {
            return;
        }
        Map<String, Subscription> subscriptions = initSubscriptions();
        try {
            new Retryer().setMaxAttempts(3).call(() -> {
                consumer = createConsumer(subscriptions);
                return null;
            });
        } catch (Exception ex) {
            throw MQException.wrap(ex);
        }
    }

    @Override
    public synchronized void shutdown() {
        available = false;
        if (consumer != null) {
            consumer.shutdown();
            consumer = null;
        }
    }

    private DefaultMQPushConsumer createConsumer(Map<String, Subscription> subscriptions) throws MQClientException {
        DefaultMQPushConsumer client = new DefaultMQPushConsumer(props.getGroup(),
                new AclClientRPCHook(new SessionCredentials(props.getAccessKey(), props.getAccessSecret())));
        client.setNamesrvAddr(props.getEndpoints());
        client.setAccessChannel(AccessChannel.CLOUD);
        client.setMessageModel(props.isBroadcasting() || envHelper.isDevelopment() ? MessageModel.BROADCASTING
                : MessageModel.CLUSTERING);
        client.setMaxReconsumeTimes(props.getMaxReconsumeTimes());
        client.setSuspendCurrentQueueTimeMillis(props.getSuspendTimeMillis());
        client.setConsumeTimeout(props.getConsumeTimeout());
        try {
            for (Subscription subscription : subscriptions.values()) {
                client.subscribe(subscription.topic, subscription.expression);
            }
            client.registerMessageListener((MessageListenerConcurrently) (messages, _) -> {
                for (MessageExt message : messages) {
                    Subscription subscription = subscriptions.get(message.getTopic());
                    if (subscription == null || !subscription.consume(message)) {
                        return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                    }
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            });
            client.start();
            LOG.info(">>>[ss-mountain-mq-rocketmq4] Initialized consumer subscriptions: {}", subscriptions.keySet());
            return client;
        } catch (MQClientException | RuntimeException ex) {
            client.shutdown();
            throw ex;
        }
    }

    private Map<String, Subscription> initSubscriptions() {
        Map<String, Subscription> subscriptions = new HashMap<>();
        for (RocketMQ4QueueProperties queue : props.getQueues()) {
            Map<String, MsgListener> listeners = listenerManager.useListeners(queue.getName());
            if (listeners == null || listeners.isEmpty()) {
                throw new MQException("No listeners of message queue: " + queue);
            }
            Map<String, MsgListener> byRealTag = listeners.entrySet().stream()
                    .collect(Collectors.toMap(
                            entry -> (Str.isEmpty(queue.getTagPrefix()) ? "" : queue.getTagPrefix()) + entry.getKey(),
                            Map.Entry::getValue));
            Subscription subscription = subscriptions.computeIfAbsent(queue.getTopic(), Subscription::new);
            if (!subscription.listeners.isEmpty() && Str.isEmpty(queue.getTagPrefix())) {
                throw new MQException(
                        "Require tagPrefix if set the same topic on multiple queues: " + queue.getTopic());
            }
            for (Map.Entry<String, MsgListener> entry : byRealTag.entrySet()) {
                if (subscription.listeners.putIfAbsent(entry.getKey(), entry.getValue()) != null) {
                    throw new MQException("Duplicate tag for topic: " + entry.getKey());
                }
            }
            subscription.expression = Str.join(subscription.listeners.keySet(), "||");
            subscription.verboseLog |= queue.isVerboseLog();
        }
        return subscriptions;
    }

    private final class Subscription {
        private final String topic;

        private final Map<String, MsgListener> listeners = new HashMap<>();

        private String expression;

        private boolean verboseLog;

        private Subscription(String topic) {
            this.topic = topic;
        }

        private boolean consume(MessageExt message) {
            if (!available) {
                return false;
            }
            if (verboseLog && LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-mq-rocketmq4] Receive message: {}", message);
            }
            if (envHelper.isDevelopment()
                    && !ProcessUtil.ensureLocalMacAddress().equals(message.getUserProperty(MessageKey.MAC.getKey()))) {
                return true;
            }
            MsgListener listener = listeners.get(message.getTags());
            if (listener == null) {
                LOG.error("[ss-mountain-mq-rocketmq4] No message listener found for tag: {}", message.getTags());
                return false;
            }
            try {
                Properties headers = new Properties();
                headers.putAll(message.getProperties());
                return listener.onMessage(message.getBody(), headers);
            } catch (Exception ex) {
                LOG.error("[ss-mountain-mq-rocketmq4] Process message error: {}", message, ex);
                return false;
            }
        }
    }
}
