package com.sunnysuperman.mountain.mq.rocketmq5;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.apache.rocketmq.client.apis.ClientException;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.message.Message;
import org.apache.rocketmq.client.apis.message.MessageBuilder;
import org.apache.rocketmq.client.apis.producer.Producer;
import org.apache.rocketmq.client.apis.producer.ProducerBuilder;
import org.apache.rocketmq.client.apis.producer.SendReceipt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.mq.MQProduceOptions;
import com.sunnysuperman.mountain.mq.MQProducerManager;

class RocketMQ5ProducerLazyInitTest {
    @ParameterizedTest
    @CsvSource({ "true,false", "false,true", "false,false" })
    void registersOnceAndStartsTheClientAccordingToTheMode(boolean lazyInit, boolean development)
            throws ClientException {
        RocketMQ5ProducerProperties properties = new RocketMQ5ProducerProperties();
        properties.setAccessKey("key");
        properties.setAccessSecret("secret");
        properties.setEndpoints("localhost:8080");
        properties.setQueues(List.of(new RocketMQ5QueueProperties("jobs", "topic", null)));
        properties.setLazyInit(lazyInit);
        properties.setMaxAttempts(1);
        RocketMQ5Producer producer = new RocketMQ5Producer(properties);
        MQProducerManager manager = new MQProducerManager();
        EnvHelper envHelper = mock(EnvHelper.class);
        when(envHelper.isDevelopment()).thenReturn(development);
        ReflectionTestUtils.setField(producer, "producerManager", manager);
        ReflectionTestUtils.setField(producer, "envHelper", envHelper);

        ClientServiceProvider provider = mock(ClientServiceProvider.class);
        ProducerBuilder producerBuilder = mock(ProducerBuilder.class, Mockito.RETURNS_SELF);
        MessageBuilder messageBuilder = mock(MessageBuilder.class, Mockito.RETURNS_SELF);
        Producer client = mock(Producer.class);
        Message message = mock(Message.class);
        when(provider.newProducerBuilder()).thenReturn(producerBuilder);
        when(provider.newMessageBuilder()).thenReturn(messageBuilder);
        when(producerBuilder.build()).thenReturn(client);
        when(messageBuilder.build()).thenReturn(message);
        CompletableFuture<SendReceipt> initialAttempt = new CompletableFuture<>();
        when(client.sendAsync(message)).thenReturn(initialAttempt)
                .thenReturn(CompletableFuture.completedFuture(mock(SendReceipt.class)));

        try (MockedStatic<ClientServiceProvider> services = mockStatic(ClientServiceProvider.class)) {
            services.when(ClientServiceProvider::loadService).thenReturn(provider);
            producer.init();
            assertSame(producer, manager.getProducer("jobs"));
            services.verify(ClientServiceProvider::loadService, times(lazyInit || development ? 0 : 1));
            producer.produce("jobs", "payload",
                    new MQProduceOptions().setTag("ready").setSync(false).setMaxAttempts(2));
            verify(client).sendAsync(message);
            initialAttempt.completeExceptionally(new IllegalStateException("Asynchronous broker failure"));
            verify(client, timeout(2000).times(2)).sendAsync(message);
            services.verify(ClientServiceProvider::loadService, times(2));
        } finally {
            producer.shutdown();
        }
    }
}
