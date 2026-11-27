package com.sunnysuperman.mountain.validation;

import java.io.IOException;
import java.io.Serial;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.StaticMethodMatcherPointcutAdvisor;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.util.ClassUtils;
import org.springframework.validation.Errors;

import jakarta.validation.Constraint;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.metadata.MethodDescriptor;

/**
 * 对 Spring 代理方法执行转换、Jakarta 方法校验和 Validated 回调。 返回值处理可选。MVC 在进入本 Advisor
 * 前校验请求体， 并由请求体通知提前完成转换。
 */
public final class MountainValidationAdvisor extends StaticMethodMatcherPointcutAdvisor {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final Class<?> REQUEST_BODY_TYPE = requestBodyType();

    private static final ClassValue<Boolean> VALIDATION_CANDIDATES = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return isValidationCandidate(type);
        }
    };

    private final transient Validator validator;
    private final boolean processReturnValue;
    private final transient ClassValue<ConcurrentHashMap<Method, InvocationPlan>> invocationPlans = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<Method, InvocationPlan> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    public MountainValidationAdvisor(Validator validator) {
        this(validator, false);
    }

    public MountainValidationAdvisor(Validator validator, boolean processReturnValue) {
        this.validator = validator;
        this.processReturnValue = processReturnValue;
        setClassFilter(VALIDATION_CANDIDATES::get);
        setAdvice((MethodInterceptor) this::validate);
    }

    @Override
    public boolean matches(Method method, Class<?> targetClass) {
        Class<?> type = targetClass == null ? method.getDeclaringClass() : targetClass;
        if (!getClassFilter().matches(type)) {
            return false;
        }
        InvocationPlan plan = invocationPlan(method, type);
        return plan.constrainedParameters() || plan.conversionParameters()
                || processReturnValue && plan.constrainedReturn();
    }

    private static boolean isValidationCandidate(Class<?> type) {
        Class<?> userClass = ClassUtils.getUserClass(type);
        if (AnnotatedElementUtils.hasAnnotation(userClass, Configuration.class)) {
            return false;
        }
        Role role = AnnotatedElementUtils.findMergedAnnotation(userClass, Role.class);
        if (role != null && role.value() == BeanDefinition.ROLE_INFRASTRUCTURE) {
            return false;
        }
        try {
            // 轻量配置类可以直接声明 @Bean 方法。
            // 读取字节码元数据，避免解析这些方法引用的可选类型。
            var reader = new SimpleMetadataReaderFactory(userClass.getClassLoader())
                    .getMetadataReader(userClass.getName());
            return !reader.getAnnotationMetadata().hasAnnotatedMethods(Bean.class.getName());
        } catch (IOException _) {
            // 动态生成的业务类可能没有 class 文件资源。
            return true;
        }
    }

    private Object validate(MethodInvocation invocation) throws Throwable {
        Object target = Objects.requireNonNull(invocation.getThis(), "target");
        Class<?> type = target.getClass();
        InvocationPlan plan = invocationPlan(invocation.getMethod(), type);
        List<Method> candidates = plan.candidates();
        boolean requestBody = plan.requestBody();
        if (!requestBody) {
            // ExecutableValidator 校验转换后的参数。
            convertParameters(invocation.getArguments(), candidates);
            if (plan.constrainedParameters()) {
                ConstraintSupport.throwIfInvalid(validator.forExecutables().validateParameters(target,
                        plan.parametersMethod(), invocation.getArguments()));
            }
        }
        // 调用本方法前，MVC 已转换并校验 @RequestBody。
        processValidatedParameters(invocation.getArguments(), candidates, requestBody);
        Object result = invocation.proceed();
        if (processReturnValue && plan.constrainedReturn()) {
            if (plan.validReturn()) {
                // 带 @Valid 的返回值也先转换再校验。
                result = ConversionProcessor.process(result);
            }
            ConstraintSupport.throwIfInvalid(
                    validator.forExecutables().validateReturnValue(target, plan.returnMethod(), result));
            if (plan.validReturn()) {
                ValidatedProcessor.process(result);
            }
        }
        return result;
    }

    private InvocationPlan invocationPlan(Method method, Class<?> type) {
        return invocationPlans.get(type).computeIfAbsent(method, candidate -> inspectInvocation(candidate, type));
    }

    private InvocationPlan inspectInvocation(Method method, Class<?> type) {
        List<Method> candidates = List.copyOf(candidateMethods(method, type));
        MethodDescriptor descriptor = validator.getConstraintsForClass(type).getConstraintsForMethod(method.getName(),
                method.getParameterTypes());
        boolean constrainedParameters = descriptor != null && descriptor.hasConstrainedParameters()
                || candidates.stream().anyMatch(MountainValidationAdvisor::hasConstrainedParameters);
        boolean constrainedReturn = descriptor != null && descriptor.hasConstrainedReturnValue()
                || candidates.stream().anyMatch(MountainValidationAdvisor::hasConstrainedReturnValue);
        Method parametersMethod = candidates.stream().filter(MountainValidationAdvisor::hasConstrainedParameters)
                .findFirst().orElse(method);
        Method returnMethod = candidates.stream().filter(MountainValidationAdvisor::hasConstrainedReturnValue)
                .findFirst().orElse(method);
        return new InvocationPlan(candidates, candidates.stream().anyMatch(MountainValidationAdvisor::hasRequestBody),
                constrainedParameters, candidates.stream().anyMatch(MountainValidationAdvisor::hasConversionParameters),
                constrainedReturn, parametersMethod, returnMethod, hasValidReturnValue(candidates));
    }

    private static void convertParameters(Object[] arguments, List<Method> candidates) {
        for (int index = 0; index < arguments.length; index++) {
            Parameter parameter = parameter(candidates, index);
            if (parameter != null && (hasValid(parameter.getAnnotations()) || hasValid(parameter.getAnnotatedType())
                    || ConversionProcessor.hasConversion(parameter.getAnnotations()))) {
                arguments[index] = ConversionProcessor.processParameter(arguments[index], parameter.getAnnotations());
            }
        }
    }

    private static void processValidatedParameters(Object[] arguments, List<Method> candidates, boolean requestBody) {
        for (int index = 0; index < arguments.length; index++) {
            Parameter parameter = parameter(candidates, index);
            if (parameter != null && (hasValid(parameter.getAnnotations()) || hasValid(parameter.getAnnotatedType())
                    || requestBody && isRequestBody(parameter))) {
                boolean invalidRequestBody = requestBody && isRequestBody(parameter) && index + 1 < arguments.length
                        && arguments[index + 1] instanceof Errors errors && errors.hasErrors();
                if (!invalidRequestBody) {
                    // BindingResult 有错误时不触发回调。
                    ValidatedProcessor.process(arguments[index]);
                }
            }
        }
    }

    private static Parameter parameter(List<Method> candidates, int index) {
        for (Method method : candidates) {
            Parameter parameter = method.getParameters()[index];
            if (hasValid(parameter.getAnnotations()) || hasValid(parameter.getAnnotatedType())
                    || ConversionProcessor.hasConversion(parameter.getAnnotations()) || isRequestBody(parameter)) {
                return parameter;
            }
        }
        return null;
    }

    private static boolean hasValidReturnValue(List<Method> candidates) {
        return candidates.stream()
                .anyMatch(method -> hasValid(method.getAnnotations()) || hasValid(method.getAnnotatedReturnType()));
    }

    private static boolean isRequestBody(Parameter parameter) {
        for (Annotation annotation : parameter.getAnnotations()) {
            if (REQUEST_BODY_TYPE != null && REQUEST_BODY_TYPE.isInstance(annotation)) {
                return true;
            }
        }
        return false;
    }

    private static Class<?> requestBodyType() {
        try {
            return Class.forName("org.springframework.web.bind.annotation.RequestBody", false,
                    MountainValidationAdvisor.class.getClassLoader());
        } catch (ClassNotFoundException _) {
            return null;
        }
    }

    private static List<Method> candidateMethods(Method method, Class<?> type) {
        Objects.requireNonNull(type, "type");
        List<Method> candidates = new ArrayList<>();
        candidates.add(method);
        addCandidate(candidates, AopUtils.getMostSpecificMethod(method, type));
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                addCandidate(candidates, current.getDeclaredMethod(method.getName(), method.getParameterTypes()));
            } catch (NoSuchMethodException _) {
                // 继续检查类层级。
            }
        }
        for (Class<?> contract : ClassUtils.getAllInterfacesForClass(type)) {
            try {
                addCandidate(candidates, contract.getMethod(method.getName(), method.getParameterTypes()));
            } catch (NoSuchMethodException _) {
                // 该接口没有声明此方法。
            }
        }
        return candidates;
    }

    private static void addCandidate(List<Method> candidates, Method method) {
        if (!candidates.contains(method)) {
            candidates.add(method);
        }
    }

    private static boolean hasRequestBody(Method method) {
        for (var parameter : method.getParameters()) {
            if (isRequestBody(parameter)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasConstrainedParameters(Method method) {
        for (var parameter : method.getParameters()) {
            if (hasConstraint(parameter.getAnnotations()) || hasConstraint(parameter.getAnnotatedType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasConversionParameters(Method method) {
        for (Parameter parameter : method.getParameters()) {
            if (ConversionProcessor.hasConversion(parameter.getAnnotations())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasConstrainedReturnValue(Method method) {
        return hasConstraint(method.getAnnotations()) || hasConstraint(method.getAnnotatedReturnType());
    }

    private static boolean hasConstraint(AnnotatedType type) {
        if (hasConstraint(type.getAnnotations())) {
            return true;
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            for (AnnotatedType argument : parameterized.getAnnotatedActualTypeArguments()) {
                if (hasConstraint(argument)) {
                    return true;
                }
            }
        }
        return type instanceof AnnotatedArrayType array && hasConstraint(array.getAnnotatedGenericComponentType());
    }

    private static boolean hasConstraint(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            Class<? extends Annotation> type = annotation.annotationType();
            if (type == Valid.class || type.isAnnotationPresent(Constraint.class)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasValid(AnnotatedType type) {
        if (hasValid(type.getAnnotations())) {
            return true;
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            for (AnnotatedType argument : parameterized.getAnnotatedActualTypeArguments()) {
                if (hasValid(argument)) {
                    return true;
                }
            }
        }
        return type instanceof AnnotatedArrayType array && hasValid(array.getAnnotatedGenericComponentType());
    }

    private static boolean hasValid(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            if (annotation.annotationType() == Valid.class) {
                return true;
            }
        }
        return false;
    }

    private record InvocationPlan(List<Method> candidates, boolean requestBody, boolean constrainedParameters,
            boolean conversionParameters, boolean constrainedReturn, Method parametersMethod, Method returnMethod,
            boolean validReturn) {
    }
}
