package com.sunnysuperman.mountain.job.xxl;

import com.sunnysuperman.mountain.job.JobRegistrar;
import com.sunnysuperman.mountain.job.executor.JobExecutor;
import com.xxl.job.core.executor.XxlJobExecutor;

public class XxlJobRegistrar implements JobRegistrar {
    private final XxlJobExecutor executor;

    public XxlJobRegistrar(XxlJobExecutor executor) {
        this.executor = executor;
    }

    @Override
    public void register(JobExecutor e) {
        executor.registryJobHandler(e.name(), new XxlJobHandler(e));
    }
}
