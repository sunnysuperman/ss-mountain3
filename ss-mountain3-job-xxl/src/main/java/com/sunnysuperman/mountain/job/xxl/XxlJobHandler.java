package com.sunnysuperman.mountain.job.xxl;

import com.sunnysuperman.mountain.job.JobException;
import com.sunnysuperman.mountain.job.JobLogger;
import com.sunnysuperman.mountain.job.executor.JobExecutor;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.IJobHandler;

class XxlJobHandler extends IJobHandler {
    private JobExecutor executor;

    public XxlJobHandler(JobExecutor executor) {
        super();
        this.executor = executor;
    }

    @Override
    public final void execute() throws Exception {
        boolean success = executor.execute();
        if (!success) {
            throw new JobException(String.format("Job '%s' failed", executor.name()));
        }
    }

    protected void info(String format, Object... args) {
        if (!XxlJobHelper.log("[ss-mountain-job-xxl] " + format, args)) {
            JobLogger.info("[ss-mountain-job-xxl] " + format, args);
        }
    }

    protected void error(Throwable e) {
        if (!XxlJobHelper.log(e)) {
            JobLogger.error("[ss-mountain-job-xxl] Job execution failed", e);
        }
    }
}
