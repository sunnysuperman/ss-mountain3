package com.sunnysuperman.mountain.validation.web;

import java.lang.reflect.Type;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import com.sunnysuperman.mountain.validation.ConversionProcessor;

/** 在 Spring MVC 执行 Jakarta 校验前转换消息转换器读取的请求体。 */
@ControllerAdvice
@ConditionalOnClass(name = "org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MountainMvcConversionAdvisor extends RequestBodyAdviceAdapter {
    @Override
    public boolean supports(MethodParameter methodParameter, Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter, Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType) {
        return ConversionProcessor.process(body);
    }
}
