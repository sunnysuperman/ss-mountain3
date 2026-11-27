package com.sunnysuperman.mountain.task;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;

class TaskHelperTest {
    @Test
    void timeoutInterruptsRunningParallelTasks() throws InterruptedException {
        ParallelTaskProperties props = new ParallelTaskProperties();
        props.setEnabled(true);
        TaskHelper helper = new TaskHelper(null, null, props);
        CountDownLatch interrupted = new CountDownLatch(1);
        CountDownLatch blocker = new CountDownLatch(1);
        helper.init();
        try {
            assertThrows(TimeoutException.class, () -> helper.runInParallel(300, () -> {
                try {
                    blocker.await();
                } catch (InterruptedException _) {
                    Thread.currentThread().interrupt();
                    interrupted.countDown();
                }
            }));
            assertTrue(interrupted.await(2, TimeUnit.SECONDS));
        } finally {
            blocker.countDown();
            helper.shutdown();
        }
    }

    @Test
    void timedParallelTasksUseCallerWhenQueueIsFull() throws Exception {
        ParallelTaskProperties properties = new ParallelTaskProperties();
        properties.setEnabled(true);
        properties.setThreadsNum(1);
        properties.setQueueCapacity(1);
        TaskHelper helper = new TaskHelper(null, null, properties);
        CountDownLatch unblockWorker = new CountDownLatch(1);
        Thread caller = Thread.currentThread();
        helper.init();
        try {
            helper.runInParallel(3000, () -> {
                try {
                    unblockWorker.await();
                } catch (InterruptedException _) {
                    Thread.currentThread().interrupt();
                }
            }, () -> {
                // 占用队列中的唯一位置。
            }, () -> {
                assertSame(caller, Thread.currentThread());
                unblockWorker.countDown();
            });
        } finally {
            unblockWorker.countDown();
            helper.shutdown();
        }
    }

    @Test
    void reportsSubmissionResultWhenUnavailableOrRejected() throws InterruptedException {
        TaskHelper unavailable = new TaskHelper(null, null, null);
        assertFalse(unavailable.addTask(() -> {
            throw new AssertionError("disabled executor must not run tasks");
        }));

        GenericTaskProperties properties = new GenericTaskProperties();
        properties.setThreadsNum(1);
        properties.setRejectHandler("AbortPolicy");
        TaskHelper helper = new TaskHelper(properties, null, null);
        CountDownLatch ran = new CountDownLatch(1);
        helper.init();
        try {
            assertTrue(helper.addTask(ran::countDown));
            assertTrue(ran.await(2, TimeUnit.SECONDS));
        } finally {
            helper.shutdown();
        }
        assertFalse(helper.addTask(ran::countDown));
    }
}
