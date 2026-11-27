package com.sunnysuperman.mountain.mq.rocketmq5;

import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.rocketmq.client.apis.ClientConfiguration;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.SessionCredentialsProvider;
import org.apache.rocketmq.client.apis.StaticSessionCredentialsProvider;
import org.apache.rocketmq.client.apis.message.Message;
import org.apache.rocketmq.client.apis.message.MessageBuilder;
import org.apache.rocketmq.client.apis.producer.Producer;
import org.apache.rocketmq.client.apis.producer.ProducerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.Retryer;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.lang.utils.Types;
import com.sunnysuperman.mountain.mq.MQException;
import com.sunnysuperman.mountain.mq.MQProduceOptions;
import com.sunnysuperman.mountain.mq.MQProducer;
import com.sunnysuperman.mountain.mq.MQProducerManager;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;

public class RocketMQ5Producer implements MQProducer {
    private static final Logger LOG = LoggerFactory.getLogger(RocketMQ5Producer.class);

    @Resource
    private MQProducerManager producerManager;

    @Resource
    private EnvHelper envHelper;

    private RocketMQ5ProducerProperties props;

    private final AtomicReference<Producer> producer = new AtomicReference<>();

    public RocketMQ5Producer(RocketMQ5ProducerProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        // 校验
        props.validate();
        props.getQueues().forEach(queue -> producerManager.register(queue.getName(), this));
        // 开发者模式下先注册队列，首次发消息时再连接 Broker。
        if (!props.isLazyInit() && !envHelper.isDevelopment()) {
            start();
        }
        LOG.info(">>>[ss-mountain-mq-rocketmq5] Initialized producer configuration");
    }

    @Override
    public void produce(String queueName, Object content, MQProduceOptions options) throws MQException {
        // 懒加载只启动客户端；队列注册已在 @PostConstruct 中完成。
        if (producer.get() == null) {
            start();
        }
        RocketMQ5QueueProperties queue = getQueue(queueName);
        byte[] contentAsBytes = serializeContent(content);
        // 生成消息
        Message msg = makeMessage(queue, contentAsBytes, options);
        // 同步 OR 异步
        boolean sync = options.getSync() != null ? options.getSync() : props.isSync();
        // 重试次数
        int maxAttempts = options.getMaxAttempts() > 0 ? options.getMaxAttempts() : props.getMaxAttempts();
        // 发送
        if (queue.isVerboseLog() && LOG.isInfoEnabled()) {
            LOG.info("[ss-mountain-mq-rocketmq5] Send message: {}, sync: {}, maxAttempts: {}", msg, sync, maxAttempts);
        }
        if (!sync) {
            Producer current = producer.get();
            if (current == null) {
                throw new MQException("Producer is shut down");
            }
            submitAsync(current, msg, Math.max(1, maxAttempts));
            return;
        }
        if (maxAttempts <= 1) {
            doSend(msg, contentAsBytes, queue.isVerboseLog());
        } else {
            try {
                new Retryer().setLogger(LOG).setMaxAttempts(maxAttempts).call(() -> {
                    doSend(msg, contentAsBytes, queue.isVerboseLog());
                    return null;
                });
            } catch (MQException e) {
                throw e;
            } catch (Exception ex) {
                throw new MQException(ex);
            }
        }
    }

    @Override
    public synchronized void shutdown() {
        Producer current = producer.getAndSet(null);
        if (current != null) {
            try {
                current.close();
            } catch (Exception e) {
                LOG.error("[ss-mountain-mq-rocketmq5] Failed to close producer", e);
            }
        }
    }

    protected byte[] serializeContent(Object content) {
        Class<?> contentType = content.getClass();
        if (content instanceof String matchedString) {
            return matchedString.getBytes(Str.UTF8_CHARSET);
        } else if (Types.isByteArray(contentType)) {
            return (byte[]) content;
        } else {
            return Jsons.writeAsBytes(content);
        }
    }

    private synchronized void start() throws MQException {
        if (producer.get() != null) {
            return;
        }
        try {
            final ClientServiceProvider provider = ClientServiceProvider.loadService();
            SessionCredentialsProvider sessionCredentialsProvider = new StaticSessionCredentialsProvider(
                    props.getAccessKey(), props.getAccessSecret());
            ClientConfiguration clientConfiguration = ClientConfiguration.newBuilder()
                    .setEndpoints(props.getEndpoints()).setCredentialProvider(sessionCredentialsProvider).build();
            final ProducerBuilder builder = provider.newProducerBuilder().setClientConfiguration(clientConfiguration)
                    .setTopics(
                            props.getQueues().stream().map(RocketMQ5QueueProperties::getTopic).toArray(String[]::new));
            producer.set(builder.build());
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-mq-rocketmq5] Producer connected");
            }
        } catch (Exception ex) {
            shutdown();
            throw new MQException("Failed to init producer", ex);
        }
    }

    private void submitAsync(Producer current, Message message, int maxAttempts) {
        for (int attempt = 1;; attempt++) {
            try {
                observeAsyncSend(current, message, attempt, maxAttempts);
                return;
            } catch (RuntimeException ex) {
                // 提交阶段的失败仍传回调用方，使事件发布方可以执行原有回退。
                if (attempt >= maxAttempts || producer.get() != current) {
                    throw new MQException("Failed to submit asynchronous message", ex);
                }
            }
        }
    }

    private void observeAsyncSend(Producer current, Message message, int attempt, int maxAttempts) {
        current.sendAsync(message).whenComplete((_, error) -> {
            if (error != null) {
                handleAsyncFailure(current, message, attempt, maxAttempts, error);
            }
        });
    }

    private void handleAsyncFailure(Producer current, Message message, int attempt, int maxAttempts, Throwable error) {
        if (producer.get() != current || attempt >= maxAttempts) {
            LOG.error("[ss-mountain-mq-rocketmq5] Asynchronous send failed after {} attempt(s)", attempt, error);
            return;
        }
        // 延迟重试，避免在 SDK 回调线程递归投递或阻塞。
        CompletableFuture.delayedExecutor(50, TimeUnit.MILLISECONDS).execute(() -> {
            if (producer.get() == current) {
                try {
                    observeAsyncSend(current, message, attempt + 1, maxAttempts);
                } catch (RuntimeException ex) {
                    handleAsyncFailure(current, message, attempt + 1, maxAttempts, ex);
                }
            }
        });
    }

    private void doSend(Message msg, byte[] contentAsBytes, boolean verboseLog) throws MQException {
        Producer current = producer.get();
        if (current == null) {
            throw new MQException("Producer is shut down");
        }
        try {
            String msgId = current.send(msg).getMessageId().toString();
            if (verboseLog && LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-mq-rocketmq5] Message sent: {}, {}", msgId,
                        new String(contentAsBytes, Str.UTF8_CHARSET));
            }
        } catch (Exception e) {
            throw new MQException("Failed to send", e);
        }
    }

    private RocketMQ5QueueProperties getQueue(String queueName) throws MQException {
        for (RocketMQ5QueueProperties queue : props.getQueues()) {
            if (queue.getName().equals(queueName)) {
                return queue;
            }
        }
        throw new MQException("No queue named: " + queueName);
    }

    private Message makeMessage(RocketMQ5QueueProperties queue, byte[] content, MQProduceOptions options)
            throws MQException {
        // 构造消息
        ClientServiceProvider provider = ClientServiceProvider.loadService();
        String topic = queue.getTopic();
        String tag = Str.isNotEmpty(queue.getTagPrefix()) ? queue.getTagPrefix() + options.getTag() : options.getTag();
        MessageBuilder msgBuilder = provider.newMessageBuilder().setTopic(topic).setTag(tag).setBody(content);
        // 设置发送时间
        Long deliveryTime = options.getDeliveryTime();
        if (deliveryTime != null) {
            msgBuilder.setDeliveryTimestamp(deliveryTime);
        }
        // 设置消息头
        Properties headers = options.getHeaders();
        if (headers != null) {
            headers.forEach((k, v) -> {
                String key = k.toString();
                String value = v.toString();
                if (key.equals("__KEY")) {
                    msgBuilder.setKeys(value);
                }
                msgBuilder.addProperty(key, value);
            });
        }
        return msgBuilder.build();
    }
}
