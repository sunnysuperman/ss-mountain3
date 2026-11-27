package com.sunnysuperman.mountain.lang.task;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 使用受管线程执行普通和定时任务。 */
public class TaskEngine implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger(TaskEngine.class);

    private final ScheduledThreadPoolExecutor executor;

    public TaskEngine(String groupName, int workerNum) {
        if (workerNum <= 0) {
            throw new IllegalArgumentException("workerNum must be positive");
        }
        executor = new ScheduledThreadPoolExecutor(workerNum,
                Thread.ofPlatform().daemon(true).name(Objects.requireNonNull(groupName) + "-", 1).factory());
        executor.setRemoveOnCancelPolicy(true);
        executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        executor.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
    }

    public void addTask(Runnable task) {
        executor.execute(guard(task));
    }

    public ScheduledFuture<Void> scheduleTask(Runnable task, long delay, long period) {
        return new RunnableScheduledFuture(
                executor.scheduleAtFixedRate(guard(task), delay, period, TimeUnit.MILLISECONDS));
    }

    public ScheduledFuture<Void> scheduleTask(Runnable task, long delay) {
        return executor.schedule(Executors.callable(guard(task), null), delay, TimeUnit.MILLISECONDS);
    }

    public void exit() {
        close();
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    public int getTasksNum() {
        return executor.getQueue().size();
    }

    private static Runnable guard(Runnable task) {
        Objects.requireNonNull(task, "task");
        return () -> {
            try {
                task.run();
            } catch (RuntimeException exception) {
                LOGGER.error("[ss-mountain-lang] Task execution failed", exception);
            }
        };
    }
}
