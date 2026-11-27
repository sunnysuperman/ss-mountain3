package com.sunnysuperman.mountain.evt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.mq.MQProducerManager;

class EvtPublisherConfigurationTest {
    @Test
    void rejectsEnabledMqWithoutAProducerManager() {
        EvtProperties properties = new EvtProperties();
        assertThrows(UnexpectedException.class, () -> new EvtPublisherImpl(properties, null, null, null, null, null));
    }

    @Test
    void allowsLocalEventsWithoutAProducerManager() {
        EvtProperties properties = new EvtProperties();
        properties.setMqDisabled(true);
        EvtPublisher publisher = assertDoesNotThrow(
                () -> new EvtPublisherImpl(properties, null, null, null, null, null));
        assertDoesNotThrow(() -> publisher.publishBatch(List.of()));
    }

    @Test
    void acceptsAProducerManagerWhenMqIsEnabled() {
        EvtProperties properties = new EvtProperties();
        MQProducerManager producers = new MQProducerManager();
        EvtPublisher publisher = assertDoesNotThrow(
                () -> new EvtPublisherImpl(properties, null, null, null, null, producers));
        assertDoesNotThrow(() -> publisher.publishBatch(List.of()));
    }
}
