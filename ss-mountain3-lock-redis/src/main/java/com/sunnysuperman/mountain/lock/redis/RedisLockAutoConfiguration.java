package com.sunnysuperman.mountain.lock.redis;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lock.LockHelper;

@AutoConfiguration
public class RedisLockAutoConfiguration {
    @Bean
    @ConfigurationProperties("ss-mountain.lock.redis")
    public RedisLockProperties lockProperties() {
        return new RedisLockProperties();
    }

    @Bean(destroyMethod = "close")
    public LockHelper lockHelper(RedisLockProperties properties, EnvHelper envHelper) {
        return new RedisLockHelper(properties, envHelper);
    }
}
