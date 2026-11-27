package com.sunnysuperman.mountain.web;

import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.exception.service.ArgumentServiceException;
import com.sunnysuperman.mountain.lang.exception.service.RuntimeServiceException;
import com.sunnysuperman.mountain.lang.exception.service.ServiceException;
import com.sunnysuperman.mountain.lang.exception.service.ServiceExceptions;
import com.sunnysuperman.mountain.lang.exception.service.ServiceLogger;
import com.sunnysuperman.mountain.lang.model.ApiResult;
import com.sunnysuperman.mountain.lang.utils.Colls;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.Obj;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.locale.ErrorLocaleBundle;
import com.sunnysuperman.mountain.web.annotation.ResponseContentType;
import com.sunnysuperman.mountain.web.view.HttpStatusView;
import com.sunnysuperman.mountain.web.view.JsonView;
import com.sunnysuperman.mountain.web.view.NoneView;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ValidationException;

public class DefaultExceptionResolver implements HandlerExceptionResolver {
    private static final Logger LOG = LoggerFactory.getLogger(DefaultExceptionResolver.class);
    private static final ServiceLogger SERVICE_LOG = new ServiceLogger(LOG);
    private static final RuntimeServiceException DEFAULT_EXCEPTION = new RuntimeServiceException();

    private final Function<Object, String> jsonSerializer;
    private final boolean withStatusMessage;
    @Resource
    private EnvHelper envHelper;
    @Resource
    private BootProperties bootProperties;
    @Resource
    private ErrorLocaleBundle errorLocaleBundle;

    public DefaultExceptionResolver() {
        this(Jsons::write, true);
    }

    protected DefaultExceptionResolver(Function<Object, String> jsonSerializer, boolean withStatusMessage) {
        this.jsonSerializer = jsonSerializer;
        this.withStatusMessage = withStatusMessage;
    }

    @PostConstruct
    public void init() {
        // 校验字串配置
        if (envHelper.isDevelopment() && envHelper.isStrictMode() && Colls.isNotEmpty(bootProperties.getScanPackages())
                && errorLocaleBundle != null) {
            errorLocaleBundle.validate(bootProperties.getScanPackages());
        }
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler,
            Exception ex) {
        // 请求异常优先处理
        ModelAndView resolved = handleBadRequest(ex);
        if (resolved != null) {
            return resolved;
        }
        // 转换异常
        Exception convertedException = convertException(ex);
        // 异常转输出
        return outputException(convertedException, handler);
    }

    protected ModelAndView handleBadRequest(Exception ex) {
        if (ex instanceof NoHandlerFoundException || ex instanceof NoResourceFoundException) {
            return resolveHttpStatus(HttpStatus.NOT_FOUND);
        }
        if (ex instanceof HttpRequestMethodNotSupportedException) {
            return resolveHttpStatus(HttpStatus.METHOD_NOT_ALLOWED);
        }
        if (ex instanceof ServletException) {
            LOG.warn("[ss-mountain-web] Bad request: {}", ex.getMessage());
            return resolveHttpStatus(HttpStatus.BAD_REQUEST);
        }
        return null;
    }

    protected Exception convertException(Exception ex) {
        // 转换各类参数校验异常，其他异常原封不动
        if (ex instanceof MethodArgumentNotValidException validationException) {
            FieldError fieldError = validationException.getBindingResult().getFieldError();
            return fieldError == null ? buildDefaultArgumentException()
                    : new ArgumentServiceException(fieldError.getField(), fieldError.getDefaultMessage());
        } else if (ex instanceof HandlerMethodValidationException validationException) {
            return validationException.isForReturnValue() ? DEFAULT_EXCEPTION
                    : buildMethodArgumentException(validationException);
        } else if (ex instanceof ValidationsException validationException) {
            String field = Str.or(validationException.getInvalidFieldName(), "request");
            String message = Str.or(validationException.getInvalidMessage(), validationException.getMessage());
            return new ArgumentServiceException(field, message);
        } else if (ex instanceof ValidationException validationException) {
            return new ArgumentServiceException(validationException.getMessage());
        } else if (isRequestArgumentException(ex)) {
            LOG.warn("[ss-mountain-web] Request handling failed: {}", ex.getMessage());
            return buildDefaultArgumentException();
        } else {
            return ex;
        }
    }

    /** 判断异常是否应当使用通用参数错误响应。 */
    protected boolean isRequestArgumentException(Exception ex) {
        return ex instanceof HttpMessageNotReadableException || ex instanceof MethodArgumentTypeMismatchException;
    }

    /** 生成默认参数异常 **/
    protected ServiceException buildDefaultArgumentException() {
        return new ArgumentServiceException("request");
    }

    /** 处理异常 **/
    protected ModelAndView outputException(Exception ex, Object handler) {
        // 记录错误日志
        SERVICE_LOG.logExceptServiceException(ex);
        // 提取业务异常
        ServiceException serviceException = Obj.or(ServiceExceptions.extract(ex, 3), DEFAULT_EXCEPTION);
        // 输出业务异常结果
        ResponseContentType responseType = handler instanceof HandlerMethod handlerMethod
                ? handlerMethod.getMethodAnnotation(ResponseContentType.class)
                : null;
        ContentType contentType = responseType == null ? ContentType.JSON : responseType.value();
        if (contentType == ContentType.JSON) {
            return new ModelAndView(new JsonView(exceptionToResult(serviceException), jsonSerializer));
        } else {
            return handleNonJsonView(ex, contentType);
        }
    }

    @SuppressWarnings("java:S1172")
    // Parameters are available to subclasses overriding this extension point.
    protected ModelAndView handleNonJsonView(Exception ex, ContentType contentType) {
        // 非JSON格式返回空，有需要覆盖
        return new ModelAndView(new NoneView());
    }

    protected Object exceptionToResult(ServiceException se) {
        ApiResult<String> result = new ApiResult<>();
        result.setErrCode(se.getErrorCode());
        result.setErrMsg(errorLocaleBundle.getErrorMsg(se));
        result.setErrData(se.getErrorData());
        return result;
    }

    private ModelAndView resolveHttpStatus(HttpStatus status) {
        return new ModelAndView(new HttpStatusView(status, withStatusMessage));
    }

    private ServiceException buildMethodArgumentException(HandlerMethodValidationException exception) {
        var results = exception.getParameterValidationResults();
        if (results.isEmpty()) {
            return buildDefaultArgumentException();
        }
        var result = results.getFirst();
        if (result instanceof ParameterErrors errors) {
            FieldError error = errors.getFieldError();
            if (error != null) {
                return new ArgumentServiceException(error.getField(), error.getDefaultMessage());
            }
        }
        var parameter = result.getMethodParameter();
        String key = Obj.or(parameter.getParameterName(), "arg" + parameter.getParameterIndex());
        return new ArgumentServiceException(key, result.getResolvableErrors().getFirst().getDefaultMessage());
    }
}
