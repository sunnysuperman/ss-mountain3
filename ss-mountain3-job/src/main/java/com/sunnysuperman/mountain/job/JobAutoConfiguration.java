package com.sunnysuperman.mountain.job;

import java.util.Map;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

import com.sunnysuperman.mountain.job.executor.JobExecutor;
import com.sunnysuperman.mountain.lang.exception.Exceptions;

@AutoConfiguration
public class JobAutoConfiguration implements SmartInitializingSingleton {
    private final ApplicationContext applicationContext;

    public JobAutoConfiguration(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @Bean
    @ConfigurationProperties("ss-mountain.job.core")
    public JobCoreProperties jobCoreProperties() {
        return new JobCoreProperties();
    }

    @Override
    public void afterSingletonsInstantiated() {
        // 添加到任务列表
        Map<String, JobExecutor> executorMap = applicationContext.getBeansOfType(JobExecutor.class);
        for (JobExecutor executor : executorMap.values()) {
            JobExecutorManager.add(executor);
        }
        // 检查任务列表是否为空
        JobCoreProperties props = applicationContext.getBean(JobCoreProperties.class);
        if (!props.isAllowEmpty() && JobExecutorManager.count() == 0) {
            throw Exceptions.wrapRuntimeException("No job executor found");
        }
        // 调用具体任务管理器注册
        JobRegistrar jobRegistrar = applicationContext.getBean(JobRegistrar.class);
        JobExecutorManager.use(jobRegistrar);
    }
}
