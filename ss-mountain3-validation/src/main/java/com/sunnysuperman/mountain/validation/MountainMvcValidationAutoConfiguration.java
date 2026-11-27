package com.sunnysuperman.mountain.validation;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

import com.sunnysuperman.mountain.validation.web.MountainMvcConversionAdvisor;

@AutoConfiguration(after = MountainValidationAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter")
@ConditionalOnBean(MountainValidationAdvisor.class)
public class MountainMvcValidationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    public MountainMvcConversionAdvisor mountainMvcConversionAdvisor() {
        return new MountainMvcConversionAdvisor();
    }
}
