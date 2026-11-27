package com.sunnysuperman.mountain.mq.rocketmq4;

import java.util.Properties;

import org.apache.rocketmq.acl.common.AclClientRPCHook;
import org.apache.rocketmq.acl.common.SessionCredentials;
import org.apache.rocketmq.client.AccessChannel;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.ProcessUtil;
import com.sunnysuperman.mountain.lang.utils.Retryer;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.lang.utils.Types;
import com.sunnysuperman.mountain.mq.MQException;
import com.sunnysuperman.mountain.mq.MQProduceOptions;
import com.sunnysuperman.mountain.mq.MQProducer;
import com.sunnysuperman.mountain.mq.MQProducerManager;
import com.sunnysuperman.mountain.mq.MessageKey;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;

public class RocketMQ4Producer implements MQProducer {
    private static final Logger LOG = LoggerFactory.getLogger(RocketMQ4Producer.class);

    @Resource
    private EnvHelper envHelper;

    @Resource
    private MQProducerManager producerManager;

    private final RocketMQ4ProducerProperties props;

    private DefaultMQProducer producer;

    private volatile boolean available = true;

    public RocketMQ4Producer(RocketMQ4ProducerProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        props.validate();
        props.getQueues().forEach(queue -> producerManager.register(queue.getName(), this));
        // 开发者模式下先注册队列，首次发消息时再连接 Broker。
        if (!props.isLazyInit() && !envHelper.isDevelopment()) {
            start();
        }
        LOG.info(">>>[ss-mountain-mq-rocketmq4] Initialized producer configuration");
    }

    @Override
    public void produce(String queueName, Object content, MQProduceOptions options) throws MQException {
        DefaultMQProducer current = start();
        RocketMQ4QueueProperties queue = getQueue(queueName);
        Message message = makeMessage(queue, serializeContent(content), options);
        boolean sync = options.getSync() != null ? options.getSync() : props.isSync();
        int maxAttempts = options.getMaxAttempts() > 0 ? options.getMaxAttempts() : props.getMaxAttempts();
        if (queue.isVerboseLog() && LOG.isInfoEnabled()) {
            LOG.info("[ss-mountain-mq-rocketmq4] Send message: {}, sync: {}, maxAttempts: {}", message, sync,
                    maxAttempts);
        }
        try {
            new Retryer().setLogger(LOG).setMaxAttempts(Math.max(1, maxAttempts)).call(() -> {
                if (sync) {
                    current.send(message, props.getSendMsgTimeoutMillis());
                } else {
                    current.sendOneway(message);
                }
                return null;
            });
        } catch (Exception ex) {
            throw MQException.wrap(ex);
        }
    }

    @Override
    public synchronized void shutdown() {
        available = false;
        if (producer != null) {
            producer.shutdown();
            producer = null;
        }
    }

    protected byte[] serializeContent(Object content) {
        if (content instanceof String string) {
            return string.getBytes(Str.UTF8_CHARSET);
        }
        if (Types.isByteArray(content.getClass())) {
            return (byte[]) content;
        }
        return Jsons.writeAsBytes(content);
    }

    private synchronized DefaultMQProducer start() {
        if (!available) {
            throw new MQException("Producer is unavailable currently");
        }
        if (producer != null) {
            return producer;
        }
        DefaultMQProducer client = new DefaultMQProducer(
                new AclClientRPCHook(new SessionCredentials(props.getAccessKey(), props.getAccessSecret())));
        if (Str.isNotEmpty(props.getGroup())) {
            client.setProducerGroup(props.getGroup());
        }
        client.setNamesrvAddr(props.getEndpoints());
        client.setAccessChannel(AccessChannel.CLOUD);
        client.setSendMsgTimeout(props.getSendMsgTimeoutMillis());
        try {
            client.start();
            producer = client;
            LOG.info("[ss-mountain-mq-rocketmq4] Producer connected");
            return client;
        } catch (Exception ex) {
            client.shutdown();
            throw new MQException("Failed to init producer", ex);
        }
    }

    private RocketMQ4QueueProperties getQueue(String queueName) {
        for (RocketMQ4QueueProperties queue : props.getQueues()) {
            if (queue.getName().equals(queueName)) {
                return queue;
            }
        }
        throw new MQException("No queue named: " + queueName);
    }

    private Message makeMessage(RocketMQ4QueueProperties queue, byte[] content, MQProduceOptions options) {
        String tag = Str.isNotEmpty(queue.getTagPrefix()) ? queue.getTagPrefix() + options.getTag() : options.getTag();
        Message message = new Message(queue.getTopic(), tag, content);
        if (options.getDeliveryTime() != null) {
            message.putUserProperty("__STARTDELIVERTIME", options.getDeliveryTime().toString());
        }
        Properties headers = options.getHeaders();
        if (headers != null) {
            headers.forEach((key, value) -> message.putUserProperty(key.toString(), value.toString()));
        }
        if (envHelper.isDevelopment()) {
            message.putUserProperty(MessageKey.MAC.getKey(), ProcessUtil.ensureLocalMacAddress());
        }
        return message;
    }
}
