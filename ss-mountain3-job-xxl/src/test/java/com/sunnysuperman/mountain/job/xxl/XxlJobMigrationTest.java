package com.sunnysuperman.mountain.job.xxl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.job.JobException;
import com.sunnysuperman.mountain.job.executor.JobExecutor;
import com.xxl.job.core.executor.XxlJobExecutor;

class XxlJobMigrationTest {
    @Test
    void registersAndExecutesAFrameworkJobWithTheNewCore() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        XxlJobExecutor executor = new XxlJobExecutor();
        new XxlJobRegistrar(executor).register(new JobExecutor() {
            @Override
            public String name() {
                return "mountain3-migration-success";
            }

            @Override
            public boolean execute() {
                calls.incrementAndGet();
                return true;
            }
        });
        executor.loadJobHandler("mountain3-migration-success").execute();
        assertEquals(1, calls.get());
    }

    @Test
    void propagatesFailedJobsToTheScheduler() {
        var handler = new XxlJobHandler(new JobExecutor() {
            @Override
            public String name() {
                return "mountain3-migration-failure";
            }

            @Override
            public boolean execute() {
                return false;
            }
        });
        assertThrows(JobException.class, handler::execute);
    }
}
