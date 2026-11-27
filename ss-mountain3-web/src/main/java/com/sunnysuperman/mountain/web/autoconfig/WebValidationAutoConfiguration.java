package com.sunnysuperman.mountain.web.autoconfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.util.ClassUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.support.MultipartResolutionDelegate;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.IOUtil;
import com.sunnysuperman.mountain.lang.utils.ProcessUtil;
import com.sunnysuperman.mountain.lang.utils.Types;
import com.sunnysuperman.mountain.web.annotation.ControllerValidationIgnored;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.servlet.http.Part;
import jakarta.validation.Valid;

@Configuration(proxyBeanMethods = false)
public class WebValidationAutoConfiguration implements SmartInitializingSingleton {
    private static final Logger LOG = LoggerFactory.getLogger(WebValidationAutoConfiguration.class);

    private static final String MULTIPART_LOCATION = "spring.servlet.multipart.location";
    private static final String MOUNTAIN_VALIDATION_ADVISOR = "com.sunnysuperman.mountain.validation.MountainValidationAdvisor";

    private final ApplicationContext applicationContext;

    private ExecutorService controllerChecks;

    private boolean stopped;

    @Resource
    private BootProperties bootProperties;

    @Resource
    private EnvHelper envHelper;

    public WebValidationAutoConfiguration(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @PreDestroy
    private synchronized void stop() {
        stopped = true;
        if (controllerChecks != null) {
            controllerChecks.shutdownNow();
        }
    }

    @Override
    public void afterSingletonsInstantiated() {
        validateUploadDir();
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public synchronized void onReady(ApplicationReadyEvent event) {
        if (event.getApplicationContext() != applicationContext || !envHelper.isDevelopment() || stopped
                || controllerChecks != null) {
            return;
        }
        controllerChecks = Executors
                .newSingleThreadExecutor(Thread.ofPlatform().daemon(true).name("web-validation").factory());
        try {
            controllerChecks
                    .execute(() -> new ControllerValidator(usesMountainValidation()).validate(applicationContext));
        } finally {
            // 已提交的检查继续执行，执行完后线程退出。
            controllerChecks.shutdown();
        }
    }

    private boolean usesMountainValidation() {
        try {
            Class<?> advisor = ClassUtils.forName(MOUNTAIN_VALIDATION_ADVISOR, applicationContext.getClassLoader());
            return applicationContext.getBeanNamesForType(advisor, true, false).length > 0;
        } catch (ClassNotFoundException _) {
            return false;
        }
    }

    private static void collectValidatedDeclarations(HandlerMethod handler, Set<String> declarations) {
        Class<?> type = handler.getBeanType();
        String controller = type.getName();
        String method = controller + "#" + handler.getMethod().getName();
        if (AnnotationUtils.findAnnotation(type, Validated.class) != null) {
            declarations.add(controller);
        }
        if (handler.hasMethodAnnotation(Validated.class)) {
            declarations.add(method);
        }
        for (MethodParameter parameter : handler.getMethodParameters()) {
            if (MergedAnnotations.from(parameter.getParameterAnnotations()).isPresent(Validated.class)) {
                declarations.add(method + " parameter " + parameter.getParameterIndex());
            }
        }
    }

    private void validateUploadDir() {
        Environment environment = applicationContext.getEnvironment();
        if (Boolean.FALSE.equals(environment.getProperty("spring.servlet.multipart.enabled", Boolean.class))) {
            return;
        }
        String location = environment.getProperty(MULTIPART_LOCATION);
        if (location == null || location.isBlank()) {
            if (hasMultipartHandler()) {
                throw new IllegalArgumentException("Configure " + MULTIPART_LOCATION + " for multipart uploads");
            }
            return;
        }
        Path directory = Path.of(location).normalize();
        if (!directory.isAbsolute()) {
            throw new IllegalArgumentException(MULTIPART_LOCATION + " must be an absolute path: " + location);
        }
        try {
            Path realDirectory = resolveExistingParents(directory);
            Path systemTemp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
            if (directory.startsWith(systemTemp) || realDirectory.startsWith(resolveExistingParents(systemTemp))
                    || isUnixTempDirectory(directory) || isUnixTempDirectory(realDirectory)) {
                throw new IllegalArgumentException(
                        MULTIPART_LOCATION + " must be outside temporary directories: " + location);
            }
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare multipart upload directory: " + location, e);
        }
    }

    private boolean hasMultipartHandler() {
        return applicationContext.getBeansOfType(RequestMappingHandlerMapping.class, false, false).values().stream()
                .flatMap(mapping -> mapping.getHandlerMethods().entrySet().stream())
                .anyMatch(entry -> entry.getKey().getConsumesCondition().getConsumableMediaTypes().stream()
                        .anyMatch(type -> "multipart".equals(type.getType()))
                        || Arrays.stream(entry.getValue().getMethodParameters()).anyMatch(this::acceptsMultipart));
    }

    private boolean acceptsMultipart(MethodParameter parameter) {
        if (parameter.hasParameterAnnotation(RequestPart.class)
                || MultipartResolutionDelegate.isMultipartArgument(parameter.nestedIfOptional())
                || MultipartHttpServletRequest.class.isAssignableFrom(parameter.getParameterType())) {
            return true;
        }
        Class<?> type = parameter.getParameterType();
        if (!parameter.hasParameterAnnotation(RequestParam.class) || !Map.class.isAssignableFrom(type)) {
            return false;
        }
        Class<?> mapType = MultiValueMap.class.isAssignableFrom(type) ? MultiValueMap.class : Map.class;
        Class<?> valueType = ResolvableType.forMethodParameter(parameter).as(mapType).getGeneric(1).resolve();
        return valueType == MultipartFile.class || valueType == Part.class;
    }

    private boolean isUnixTempDirectory(Path directory) {
        // macOS 会将 /tmp 和 /var 解析到 /private 下。
        return directory.startsWith("/tmp") || directory.startsWith("/var/tmp") || directory.startsWith("/private/tmp")
                || directory.startsWith("/private/var/tmp");
    }

    private Path resolveExistingParents(Path path) throws IOException {
        Path existing = path;
        while (existing.getParent() != null && Files.notExists(existing)) {
            existing = existing.getParent();
        }
        return existing.toRealPath().resolve(existing.relativize(path));
    }

    private class ControllerValidator {
        private final StringBuilder errors = new StringBuilder();
        private final boolean mountainValidation;

        private ControllerValidator(boolean mountainValidation) {
            this.mountainValidation = mountainValidation;
        }

        public void validate(ApplicationContext context) {
            if (mountainValidation) {
                validateControllerAnnotations(context);
            }
            String[] packages = bootProperties.getScanPackages();
            Arrays.stream(context.getBeanNamesForAnnotation(Controller.class)).map(name -> context.getType(name, false))
                    .filter(Objects::nonNull).map(ClassUtils::getUserClass).distinct()
                    .filter(type -> packages != null && Arrays.stream(packages)
                            .anyMatch(prefix -> type.getPackageName().equals(prefix)
                                    || type.getPackageName().startsWith(prefix + ".")))
                    .forEach(this::doValidateController);
            if (!errors.isEmpty()) {
                errors.insert(0, "[ss-mountain-web] Controller validation failed" + IOUtil.LINE);
                if (envHelper.isStrictMode()) {
                    ProcessUtil.exitWithMessage(errors.toString(), null);
                } else if (LOG.isErrorEnabled()) {
                    LOG.error(errors.toString());
                }
            }
            LOG.info(">>>[ss-mountain-web] Initialized controller checks");
        }

        private void validateControllerAnnotations(ApplicationContext context) {
            Set<String> declarations = new TreeSet<>();
            context.getBeansOfType(RequestMappingHandlerMapping.class, false, false).values()
                    .forEach(mapping -> mapping.getHandlerMethods().values()
                            .forEach(handler -> collectValidatedDeclarations(handler, declarations)));
            if (!declarations.isEmpty()) {
                appendError("@Validated is not supported on MVC controllers with Mountain Validation:" + IOUtil.LINE
                        + String.join(IOUtil.LINE, declarations));
            }
        }

        private void doValidateController(Class<?> type) {
            if (type.isAnnotationPresent(ControllerValidationIgnored.class)) {
                return;
            }
            Arrays.stream(type.getDeclaredMethods()).forEach(method -> {
                if (!Modifier.isPublic(method.getModifiers())) {
                    return;
                }
                // 忽略校验
                if (method.isAnnotationPresent(ControllerValidationIgnored.class)) {
                    return;
                }
                // 校验请求映射
                validateRequestMapping(method, type);
                // 校验请求参数
                if (mountainValidation) {
                    validateRequestParams(method, type);
                }
            });
        }

        private void appendError(String s) {
            errors.append(s).append(IOUtil.LINE);
        }

        private void validateRequestParams(Method method, Class<?> type) {
            Arrays.stream(method.getParameters()).forEach(param -> {
                if (!param.isAnnotationPresent(RequestBody.class)) {
                    return;
                }
                Class<?> paramType = param.getType();
                // body如果是原始数据(String或字节数组)，不校验@Valid
                if (paramType == String.class || Types.isByteArray(paramType)) {
                    return;
                }
                if (Arrays.stream(param.getAnnotations())
                        .noneMatch(annotation -> annotation.annotationType() == Valid.class)) {
                    appendError("Consider to use @Valid for " + type.getCanonicalName() + "/" + method.getName());
                }
            });
        }

        private void validateRequestMapping(Method method, Class<?> type) {
            Object mapping = getRequestMapping(method);
            if (mapping == null) {
                appendError("No RequestMapping for " + type.getCanonicalName() + "/" + method.getName());
                return;
            }
            if (!isValidMapping(method, mapping)) {
                appendError("Bad RequestMapping path for " + type.getCanonicalName() + "/" + method.getName());
            }
        }

        private Object getRequestMapping(Method method) {
            Object postMapping = method.getAnnotation(PostMapping.class);
            if (postMapping != null) {
                return postMapping;
            }
            Object getMapping = method.getAnnotation(GetMapping.class);
            if (getMapping != null) {
                return getMapping;
            }
            return method.getAnnotation(RequestMapping.class);
        }

        private boolean isValidMapping(Method method, Object mapping) {
            String[] mappingValues;
            try {
                mappingValues = (String[]) mapping.getClass().getMethod("value").invoke(mapping);
            } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException
                    | NoSuchMethodException | SecurityException e) {
                LOG.error("[ss-mountain-web] Controller validation failed", e);
                return false;
            }
            String mappingValue = (mappingValues == null || mappingValues.length == 0) ? null : mappingValues[0];
            if (mappingValue == null || !mappingValue.startsWith("/")) {
                return false;
            }
            // "/submodule/action"
            mappingValue = mappingValue.substring(1);
            // "/get/{id}"
            int placeholderIndex = mappingValue.indexOf('{');
            if (placeholderIndex >= 0) {
                mappingValue = mappingValue.substring(0, placeholderIndex - 1);
            }
            int lastPathIndex = mappingValue.lastIndexOf("/");
            if (lastPathIndex >= 0) {
                mappingValue = mappingValue.substring(lastPathIndex + 1);
            }
            return mappingValue.equals(method.getName());
        }
    }
}
