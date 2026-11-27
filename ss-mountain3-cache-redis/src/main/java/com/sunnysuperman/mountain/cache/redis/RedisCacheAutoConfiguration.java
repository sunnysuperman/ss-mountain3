package com.sunnysuperman.mountain.cache.redis;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.cache.CacheFactory;
import com.sunnysuperman.mountain.task.TaskAutoConfiguration;
import com.sunnysuperman.mountain.task.TaskHelper;

@AutoConfiguration
@Import({ TaskAutoConfiguration.class })
public class RedisCacheAutoConfiguration {
    @Bean
    @ConfigurationProperties("ss-mountain.cache.redis")
    public RedisCacheProperties redisCacheProperties() {
        return new RedisCacheProperties();
    }

    @Bean
    public CacheFactory cacheFactory(RedisCacheProperties properties, EnvHelper envHelper, TaskHelper taskHelper) {
        return new RedisCacheFactory(properties, envHelper, taskHelper);
    }
}
