package com.sunnysuperman.mountain.mq;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class MQAutoConfiguration {
    @Bean
    public MessageListenerManager messageListenerManager() {
        return new MessageListenerManager();
    }

    @Bean
    public MQConsumerManager mqConsumerManager(MessageListenerManager messageListenerManager,
            ApplicationContext applicationContext) {
        return new MQConsumerManager(messageListenerManager, applicationContext);
    }

    @Bean
    public MQProducerManager mqProducerManager() {
        return new MQProducerManager();
    }
}
