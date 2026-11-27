package com.sunnysuperman.mountain.lang.test.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.task.TaskEngine;

class TaskEngineTest {
    @Test
    void exposesTheLifecycleOfAPeriodicTask() {
        CountDownLatch task = new CountDownLatch(1);
        try (TaskEngine engine = new TaskEngine("future-test", 1)) {
            var future = engine.scheduleTask(task::countDown, TimeUnit.DAYS.toMillis(1), 1000);
            assertTrue(future.getDelay(TimeUnit.MILLISECONDS) > 0);
            assertEquals(0, future.compareTo(future));
            assertThrows(TimeoutException.class, () -> future.get(1, TimeUnit.MILLISECONDS));
            assertTrue(future.cancel(false));
            assertTrue(future.isCancelled());
            assertTrue(future.isDone());
            assertThrows(CancellationException.class, future::get);
            assertThrows(CancellationException.class, () -> future.get(1, TimeUnit.MILLISECONDS));
        }
    }

    @Test
    void executesImmediateAndDelayedTasks() throws InterruptedException {
        CountDownLatch tasks = new CountDownLatch(2);
        try (TaskEngine engine = new TaskEngine("task-test", 1)) {
            engine.addTask(tasks::countDown);
            engine.scheduleTask(tasks::countDown, 10);
            assertTrue(tasks.await(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void cancellationRemovesDelayedTasks() {
        try (TaskEngine engine = new TaskEngine("cancel-test", 1)) {
            var task = engine.scheduleTask(() -> {
                throw new IllegalStateException("Cancelled task must not execute");
            }, TimeUnit.DAYS.toMillis(1));
            assertEquals(1, engine.getTasksNum());
            assertTrue(task.cancel(false));
            assertEquals(0, engine.getTasksNum());
        }
    }

    @Test
    void periodicTaskSurvivesAnExecutionFailure() throws InterruptedException {
        CountDownLatch completed = new CountDownLatch(1);
        AtomicInteger attempts = new AtomicInteger();
        try (TaskEngine engine = new TaskEngine("periodic-test", 1)) {
            engine.scheduleTask(() -> {
                if (attempts.incrementAndGet() == 1) {
                    throw new IllegalStateException("Expected first execution failure");
                }
                completed.countDown();
            }, 0, 10);
            assertTrue(completed.await(5, TimeUnit.SECONDS));
            assertTrue(attempts.get() >= 2);
        }
    }

    @Test
    void rejectsWorkAfterShutdown() {
        try (TaskEngine engine = new TaskEngine("closed-test", 1)) {
            engine.exit();
            CountDownLatch task = new CountDownLatch(1);
            assertThrows(RejectedExecutionException.class, () -> engine.addTask(task::countDown));
            assertThrows(RejectedExecutionException.class, () -> engine.scheduleTask(task::countDown, 10));
        }

    }
}
