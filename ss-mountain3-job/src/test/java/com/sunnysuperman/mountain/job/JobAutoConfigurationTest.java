package com.sunnysuperman.mountain.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

import com.sunnysuperman.mountain.job.executor.JobExecutor;

class JobAutoConfigurationTest {
    @Test
    void registersJobsBeforeContextRefreshedEvent() {
        List<String> registered = new ArrayList<>();
        AtomicBoolean checkedBeforeOtherStartupCallbacks = new AtomicBoolean();
        AtomicBoolean checkedDuringRefresh = new AtomicBoolean();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(JobAutoConfiguration.class);
            context.registerBean(JobExecutor.class, () -> new JobExecutor() {
                @Override
                public String name() {
                    return "sample-job";
                }

                @Override
                public boolean execute() {
                    return true;
                }
            });
            context.registerBean(JobRegistrar.class, () -> executor -> registered.add(executor.name()));
            context.registerBean(SmartInitializingSingleton.class,
                    () -> () -> checkedBeforeOtherStartupCallbacks.set(registered.equals(List.of("sample-job"))));
            context.addApplicationListener(event -> {
                if (event instanceof ContextRefreshedEvent) {
                    checkedDuringRefresh.set(registered.equals(List.of("sample-job")));
                }
            });
            context.refresh();
        }
        assertTrue(checkedBeforeOtherStartupCallbacks.get());
        assertTrue(checkedDuringRefresh.get());
        assertEquals(List.of("sample-job"), registered);
    }
}
