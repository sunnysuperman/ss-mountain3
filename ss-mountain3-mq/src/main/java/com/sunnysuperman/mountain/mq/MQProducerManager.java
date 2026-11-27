package com.sunnysuperman.mountain.mq;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

import jakarta.annotation.PreDestroy;

public class MQProducerManager {
    private Map<String, MQProducer> producerMap = new ConcurrentHashMap<>();

    @PreDestroy
    public void shutdown() {
        producerMap.values().forEach(MQProducer::shutdown);
    }

    public MQProducer getProducer(String name) {
        return producerMap.get(name);
    }

    public synchronized void register(String name, MQProducer producer) {
        if (producerMap.put(name, producer) != null) {
            throw new UnexpectedException("Duplicate producer name: " + name);
        }
    }
}
