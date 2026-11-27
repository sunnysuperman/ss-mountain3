package com.sunnysuperman.mountain.mq.rocketmq5;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;

class RocketMQ5ConsumerBufferTest {
    @Test
    void copiesOnlyRemainingBytesWithoutChangingTheSourceBuffer() {
        byte[] bytes = { 0, 1, 2, 3, 4 };
        ByteBuffer heap = ByteBuffer.wrap(bytes);
        heap.position(1);
        heap.limit(4);
        ByteBuffer direct = ByteBuffer.allocateDirect(5);
        direct.put(bytes);
        direct.position(1);
        direct.limit(4);

        assertArrayEquals(new byte[] { 1, 2, 3 }, RocketMQ5Consumer.byteBuffer2ByteArray(heap));
        assertArrayEquals(new byte[] { 1, 2, 3 }, RocketMQ5Consumer.byteBuffer2ByteArray(direct));
        assertEquals(1, heap.position());
        assertEquals(1, direct.position());
    }
}
