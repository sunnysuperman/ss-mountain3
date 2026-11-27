package com.sunnysuperman.mountain.validation;

import org.springframework.boot.context.properties.ConfigurationPropertiesBindHandlerAdvisor;
import org.springframework.boot.context.properties.bind.AbstractBindHandler;
import org.springframework.boot.context.properties.bind.BindContext;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Validator;

/**
 * Spring Boot 绑定配置属性时执行输入处理流程。
 */
public final class MountainConfigurationPropertiesAdvisor implements ConfigurationPropertiesBindHandlerAdvisor {
    private final Validator validator;

    public MountainConfigurationPropertiesAdvisor(Validator validator) {
        this.validator = validator;
    }

    @Override
    public BindHandler apply(BindHandler bindHandler) {
        return new PipelineBindHandler(bindHandler);
    }

    private final class PipelineBindHandler extends AbstractBindHandler {
        private PipelineBindHandler(BindHandler parent) {
            super(parent);
        }

        @Override
        public Object onSuccess(ConfigurationPropertyName name, Bindable<?> target, BindContext context,
                Object result) {
            // Boot 的 ValidationBindHandler 稍后才校验，因此先转换
            // 不加载这些类。
            return super.onSuccess(name, target, context, ConversionProcessor.process(result));
        }

        @Override
        public void onFinish(ConfigurationPropertyName name, Bindable<?> target, BindContext context, Object result)
                throws Exception {
            if (context.getDepth() != 0) {
                super.onFinish(name, target, context, result);
                return;
            }
            var boundValue = target.getValue();
            Object value = result == null && boundValue != null ? boundValue.get() : result;
            if (result == null && value != null) {
                // 已有 @Bean 实例可以原地绑定，不一定会返回新的根对象。
                value = ConversionProcessor.process(value);
            }
            // 调用父级处理器时，Boot 会校验带 @Validated 的配置。
            super.onFinish(name, target, context, result);
            if (value != null) {
                if (target.getAnnotation(Validated.class) == null) {
                    // 其他情况使用本模块选择的 Jakarta Validator。
                    ConstraintSupport.throwIfInvalid(validator.validate(value));
                }
                ValidatedProcessor.process(value);
            }
        }
    }
}
