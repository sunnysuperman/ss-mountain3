package com.sunnysuperman.mountain.lang.task;

import java.util.concurrent.Delayed;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 为定时 Runnable 任务提供明确的 Void 结果类型。 */
final class RunnableScheduledFuture implements ScheduledFuture<Void> {
    private final ScheduledFuture<?> delegate;

    RunnableScheduledFuture(ScheduledFuture<?> delegate) {
        this.delegate = delegate;
    }

    @Override
    public long getDelay(TimeUnit unit) {
        return delegate.getDelay(unit);
    }

    @Override
    public int compareTo(Delayed other) {
        if (other == this) {
            return 0;
        }
        if (other instanceof RunnableScheduledFuture scheduled) {
            return delegate.compareTo(scheduled.delegate);
        }
        return delegate.compareTo(other);
    }

    @Override
    public boolean cancel(boolean mayInterruptIfRunning) {
        return delegate.cancel(mayInterruptIfRunning);
    }

    @Override
    public Void get() throws InterruptedException, ExecutionException {
        delegate.get();
        return null;
    }

    @Override
    public Void get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        delegate.get(timeout, unit);
        return null;
    }

    @Override
    public boolean isCancelled() {
        return delegate.isCancelled();
    }

    @Override
    public boolean isDone() {
        return delegate.isDone();
    }
}
