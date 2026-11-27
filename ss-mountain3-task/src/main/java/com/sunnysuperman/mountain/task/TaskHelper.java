package com.sunnysuperman.mountain.task;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.threadpool.ScheduledThreadPoolExecutor;
import com.sunnysuperman.mountain.lang.threadpool.ThreadPoolExecutors;
import com.sunnysuperman.mountain.lang.utils.Jsons;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

public class TaskHelper {
    private static final Logger LOG = LoggerFactory.getLogger(TaskHelper.class);

    private GenericTaskProperties genericTaskProperties;

    private ScheduledTaskProperties scheduledTaskProperties;

    private ParallelTaskProperties parallelTaskProperties;

    private Executor genericExecutor;

    private ScheduledThreadPoolExecutor scheduledExecutor;

    private Executor parallelExecutor;

    public TaskHelper(GenericTaskProperties genericTaskProperties, ScheduledTaskProperties scheduledTaskProperties,
            ParallelTaskProperties parallelTaskProperties) {
        super();
        this.genericTaskProperties = genericTaskProperties;
        this.scheduledTaskProperties = scheduledTaskProperties;
        this.parallelTaskProperties = parallelTaskProperties;
    }

    @PostConstruct
    public void init() {
        // 普通线程池
        if (genericTaskProperties != null && genericTaskProperties.isEnabled()) {
            genericExecutor = ThreadPoolExecutors.newExecutor(genericTaskProperties);
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-task] Configured general executor: {}", Jsons.write(genericTaskProperties));
            }
        }
        // 定时线程池
        if (scheduledTaskProperties != null && scheduledTaskProperties.isEnabled()) {
            scheduledExecutor = ThreadPoolExecutors.newScheduledExecutor(scheduledTaskProperties);
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-task] Configured scheduled executor: {}", Jsons.write(scheduledTaskProperties));
            }
        }
        // 并行工作线程池
        if (parallelTaskProperties != null && parallelTaskProperties.isEnabled()) {
            // 队列满时按配置的拒绝策略处理，CallerRunsPolicy 由调用线程执行。
            parallelExecutor = ThreadPoolExecutors.newExecutor(parallelTaskProperties);
            if (LOG.isInfoEnabled()) {
                LOG.info("[ss-mountain-task] Configured parallel executor: {}", Jsons.write(parallelTaskProperties));
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        shutdownExecutor(genericExecutor);
        if (scheduledExecutor != null) {
            scheduledExecutor.close();
        }
        shutdownExecutor(parallelExecutor);
    }

    public boolean addTask(Runnable task) {
        if (genericExecutor == null) {
            LOG.error("[ss-mountain-task] Add task failed: generic task executor is not configured");
            return false;
        }
        try {
            genericExecutor.execute(task);
            return true;
        } catch (Exception ex) {
            LOG.error("[ss-mountain-task] Add task failed", ex);
            return false;
        }
    }

    public boolean scheduleTask(Runnable task, long delay) {
        if (scheduledExecutor == null) {
            throw new UnsupportedOperationException("未设置延迟任务线程池");
        }
        return scheduledExecutor.schedule(task, delay);
    }

    /** 超时包含任务提交。CallerRunsPolicy 同步执行任务时，只能在任务返回后检查截止时间。 */
    public void runInParallel(long timeoutInMillis, Stream<Runnable> tasks)
            throws InterruptedException, ExecutionException, TimeoutException {
        if (parallelExecutor == null) {
            throw new UnsupportedOperationException("未设置并行任务线程池");
        }
        boolean timed = timeoutInMillis > 0;
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutInMillis);
        var completions = new ExecutorCompletionService<Void>(parallelExecutor);
        List<Future<Void>> submitted = new ArrayList<>();
        try {
            var iterator = tasks.iterator();
            while (iterator.hasNext()) {
                if (timed && deadline - System.nanoTime() <= 0) {
                    throw new TimeoutException("Parallel task submission timed out");
                }
                submitted.add(completions.submit(iterator.next(), null));
            }
            for (int index = 0; index < submitted.size(); index++) {
                long remainingNanos = deadline - System.nanoTime();
                if (timed && remainingNanos <= 0) {
                    throw new TimeoutException("Parallel tasks timed out");
                }
                Future<Void> completed = timed ? completions.poll(remainingNanos, TimeUnit.NANOSECONDS)
                        : completions.take();
                if (completed == null) {
                    throw new TimeoutException("Parallel tasks timed out");
                }
                completed.get();
            }
        } finally {
            // 已完成的任务不受影响，未完成的任务收到取消和中断信号。
            submitted.forEach(task -> task.cancel(true));
        }
    }

    public void runInParallel(long timeoutInMillis, Runnable... tasks)
            throws InterruptedException, ExecutionException, TimeoutException {
        runInParallel(timeoutInMillis, Arrays.stream(tasks));
    }

    public void runInParallel(Runnable... tasks) throws InterruptedException, ExecutionException, TimeoutException {
        runInParallel(0, Arrays.stream(tasks));
    }

    public void runInParallel(long timeoutInMillis, List<Runnable> tasks)
            throws InterruptedException, ExecutionException, TimeoutException {
        runInParallel(timeoutInMillis, tasks.stream());
    }

    public void runInParallel(List<Runnable> tasks) throws InterruptedException, ExecutionException, TimeoutException {
        runInParallel(0, tasks.stream());
    }

    public boolean isGenericTasksEnabled() {
        return genericExecutor != null;
    }

    public boolean isScheduledTasksEnabled() {
        return scheduledExecutor != null;
    }

    public boolean isParallelTasksEnabled() {
        return parallelExecutor != null;
    }

    private static void shutdownExecutor(Executor executor) {
        if (executor instanceof ExecutorService executorService) {
            executorService.shutdown();
        }
    }
}
