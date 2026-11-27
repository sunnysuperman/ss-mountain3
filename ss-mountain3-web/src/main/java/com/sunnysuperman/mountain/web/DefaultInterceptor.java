package com.sunnysuperman.mountain.web;

import org.springframework.core.Ordered;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.web.annotation.DevMode;
import com.sunnysuperman.mountain.web.context.Context;
import com.sunnysuperman.mountain.web.context.ContextThreadLocal;
import com.sunnysuperman.mountain.web.crossdomain.CrossDomainProperties;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public abstract class DefaultInterceptor implements AsyncHandlerInterceptor {
    @Resource
    private EnvHelper envHelper;
    @Resource
    private CrossDomainProperties crossDomainProperties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 跨域处理
        if (crossDomainProperties.isEnabled() && CrossDomainHandler.handle(request, response, crossDomainProperties)) {
            return false;
        }
        if (!(handler instanceof HandlerMethod)) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return false;
        }
        HandlerMethod handlerMethod = (HandlerMethod) handler;
        // 除了开发环境，屏蔽测试接口
        if (!envHelper.isDevelopment() && handlerMethod.getMethodAnnotation(DevMode.class) != null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return false;
        }
        // 上下文
        Context context = newContext(request, response, handler);
        if (context != null) {
            ContextThreadLocal.getInstance().set(context);
        }
        return true;
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response,
            Object handler) {
        ContextThreadLocal.getInstance().remove();
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex)
            throws Exception {
        // 清除上下文
        ContextThreadLocal.getInstance().remove();
    }

    /** 注册拦截器 **/
    public InterceptorRegistration register(InterceptorRegistry registry) {
        var environment = envHelper.getEnv();
        String docs = environment.getProperty("springdoc.api-docs.path", "/v3/api-docs");
        String ui = environment.getProperty("springdoc.swagger-ui.path", "/swagger-ui.html");
        return registry.addInterceptor(this).order(Ordered.HIGHEST_PRECEDENCE).addPathPatterns("/**")
                .excludePathPatterns("/swagger-ui/**", ui, docs, docs + ".yaml", docs + "/**");
    }

    /** 新建上下文 **/
    protected abstract Context newContext(HttpServletRequest request, HttpServletResponse response, Object handler);
}
