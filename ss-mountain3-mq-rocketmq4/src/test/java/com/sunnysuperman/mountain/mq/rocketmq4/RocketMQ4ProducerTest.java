package com.sunnysuperman.mountain.mq.rocketmq4;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Properties;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.mq.MQProduceOptions;
import com.sunnysuperman.mountain.mq.MQProducerManager;

class RocketMQ4ProducerTest {
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void registersQueueInBothModesAndConnectsEagerlyOnlyOutsideDevelopmentMode(boolean development) throws Exception {
        RocketMQ4ProducerProperties props = new RocketMQ4ProducerProperties();
        props.setAccessKey("key");
        props.setAccessSecret("secret");
        props.setEndpoints("localhost:9876");
        props.setQueues(List.of(new RocketMQ4QueueProperties("orders", "topic-orders", null)));
        RocketMQ4Producer producer = new RocketMQ4Producer(props);
        EnvHelper envHelper = mock(EnvHelper.class);
        when(envHelper.isDevelopment()).thenReturn(development);
        MQProducerManager manager = new MQProducerManager();
        ReflectionTestUtils.setField(producer, "envHelper", envHelper);
        ReflectionTestUtils.setField(producer, "producerManager", manager);

        try (var clients = mockConstruction(DefaultMQProducer.class)) {
            producer.init();
            assertSame(producer, manager.getProducer("orders"));
            assertEquals(development ? 0 : 1, clients.constructed().size());
            if (!development) {
                verify(clients.constructed().getFirst()).start();
            }
        } finally {
            producer.shutdown();
        }
    }

    @Test
    void mapsScheduledMessageToAliyun4Property() throws Exception {
        RocketMQ4ProducerProperties props = new RocketMQ4ProducerProperties();
        props.setQueues(List.of(new RocketMQ4QueueProperties("orders", "topic-orders", "dev-")));
        props.setSync(true);
        props.setSendMsgTimeoutMillis(1500);
        RocketMQ4Producer producer = new RocketMQ4Producer(props);
        EnvHelper envHelper = mock(EnvHelper.class);
        when(envHelper.isDevelopment()).thenReturn(false);
        ReflectionTestUtils.setField(producer, "envHelper", envHelper);
        DefaultMQProducer client = mock(DefaultMQProducer.class);
        ReflectionTestUtils.setField(producer, "producer", client);

        long deliveryTime = 1_800_000_000_000L;
        Properties headers = new Properties();
        headers.setProperty("trace", "123");
        producer.produce("orders", "hello", new MQProduceOptions().setTag("created").setDeliveryTime(deliveryTime)
                .setHeaders(headers).setMaxAttempts(1));

        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(client).send(message.capture(), anyLong());
        assertEquals("topic-orders", message.getValue().getTopic());
        assertEquals("dev-created", message.getValue().getTags());
        assertEquals("hello", new String(message.getValue().getBody()));
        assertEquals(String.valueOf(deliveryTime), message.getValue().getUserProperty("__STARTDELIVERTIME"));
        assertEquals("123", message.getValue().getUserProperty("trace"));
        verify(client, never()).sendOneway(any());
    }
}
