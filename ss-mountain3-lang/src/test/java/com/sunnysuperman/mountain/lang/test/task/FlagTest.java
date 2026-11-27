package com.sunnysuperman.mountain.lang.test.task;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.concurrent.Flag;
import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

class FlagTest {
    @Test
    void observesStateAfterItIsSet() {
        Flag flag = new Flag();
        assertFalse(flag.isTrue());
        assertFalse(flag.waitUntilTrue(1));
        flag.setAsTrue();
        assertTrue(flag.isTrue());
        assertTrue(flag.waitUntilTrue(1));
    }

    @Test
    void preservesTheInterruptedStatus() {
        Flag flag = new Flag();
        Thread.currentThread().interrupt();
        try {
            assertThrows(UnexpectedException.class, () -> flag.waitUntilTrue(0));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
