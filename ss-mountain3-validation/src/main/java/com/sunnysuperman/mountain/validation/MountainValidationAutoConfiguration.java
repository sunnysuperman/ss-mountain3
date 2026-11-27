package com.sunnysuperman.mountain.validation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Role;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import jakarta.validation.ValidationProviderResolver;

@AutoConfiguration(beforeName = "org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration")
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class MountainValidationAutoConfiguration {
    private static final Logger LOG = LoggerFactory.getLogger(MountainValidationAutoConfiguration.class);

    @Bean
    @Primary
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    @ConditionalOnMissingBean(jakarta.validation.Validator.class)
    public LocalValidatorFactoryBean mountainValidator(ObjectProvider<ValidationProviderResolver> resolvers) {
        LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean() {
            @Override
            public void afterPropertiesSet() {
                super.afterPropertiesSet();
                LOG.info(">>>[ss-mountain-validation] Initialized Jakarta Validation with {}",
                        getValidator().getClass().getSimpleName());
            }
        };
        factory.setValidationProviderResolver(resolvers.getIfAvailable(MountainValidationProviderResolver::new));
        return factory;
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    @ConditionalOnMissingBean(ValidationHelper.class)
    public ValidationHelper validationHelper(jakarta.validation.Validator validator) {
        return new ValidationHelper(validator);
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public MountainValidationAdvisor mountainValidationAdvisor(jakarta.validation.Validator validator,
            @Value("${ss-mountain.validation.process-return-value:false}") boolean processReturnValue) {
        return new MountainValidationAdvisor(validator, processReturnValue);
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public MountainConfigurationPropertiesAdvisor mountainConfigurationPropertiesAdvisor(
            jakarta.validation.Validator validator) {
        return new MountainConfigurationPropertiesAdvisor(validator);
    }
}
