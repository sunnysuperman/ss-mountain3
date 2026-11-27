package com.sunnysuperman.mountain.task;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.threadpool.ThreadPoolExecutorProperties;
import com.sunnysuperman.mountain.lang.threadpool.ThreadPoolExecutors;

public class TaskExecutor implements AutoCloseable {
    TaskHelper taskHelper;
    ThreadPoolExecutorProperties props;
    Executor executor;

    private TaskExecutor() {
    }

    public static TaskExecutor of(TaskHelper taskHelper, TaskExecutorProperties props) {
        TaskExecutor wrap = new TaskExecutor();
        wrap.taskHelper = taskHelper;
        if (props.isUseGeneric()) {
            if (!taskHelper.isGenericTasksEnabled()) {
                throw new UnexpectedException("Ensure task.generic.enabled!!!");
            }
        } else {
            wrap.executor = ThreadPoolExecutors.newExecutor(props.getExecutor());
        }
        return wrap;
    }

    public void execute(Runnable task) {
        if (executor != null) {
            executor.execute(task);
        } else if (!taskHelper.addTask(task)) {
            throw new RejectedExecutionException("Failed to submit task to the generic executor");
        }
    }

    @Override
    public void close() {
        if (executor instanceof ExecutorService service) {
            service.shutdownNow();
        }
    }
}
