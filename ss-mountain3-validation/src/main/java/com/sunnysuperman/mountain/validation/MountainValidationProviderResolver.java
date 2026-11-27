package com.sunnysuperman.mountain.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

import jakarta.validation.ValidationException;
import jakarta.validation.ValidationProviderResolver;
import jakarta.validation.spi.ValidationProvider;

/**
 * 通过 Java SPI 发现 Jakarta 校验提供方，并按固定规则选择。 应用只引入一个外部提供方时，它优先于 Mountain 的后备实现。
 */
public final class MountainValidationProviderResolver implements ValidationProviderResolver {
    private final List<ValidationProvider<?>> providers;

    public MountainValidationProviderResolver() {
        this(discover());
    }

    MountainValidationProviderResolver(List<ValidationProvider<?>> discovered) {
        providers = order(discovered);
    }

    @Override
    public List<ValidationProvider<?>> getValidationProviders() {
        return providers;
    }

    private static List<ValidationProvider<?>> discover() {
        List<ValidationProvider<?>> discovered = new ArrayList<>();
        try {
            for (ValidationProvider<?> provider : ServiceLoader.load(ValidationProvider.class)) {
                discovered.add(provider);
            }
        } catch (ServiceConfigurationError exception) {
            throw new ValidationException("Cannot discover Jakarta Validation providers", exception);
        }
        return discovered;
    }

    private static List<ValidationProvider<?>> order(List<ValidationProvider<?>> discovered) {
        Map<Class<?>, ValidationProvider<?>> unique = new LinkedHashMap<>();
        for (ValidationProvider<?> provider : discovered) {
            unique.putIfAbsent(provider.getClass(), provider);
        }
        List<ValidationProvider<?>> external = unique.values().stream()
                .filter(provider -> !(provider instanceof MountainValidationProvider)).toList();
        if (external.size() > 1) {
            throw new ValidationException("Multiple external Jakarta Validation providers discovered: "
                    + external.stream().map(provider -> provider.getClass().getName()).toList()
                    + "; provide a ValidationProviderResolver bean to choose one");
        }
        List<ValidationProvider<?>> ordered = new ArrayList<>(external);
        unique.values().stream().filter(MountainValidationProvider.class::isInstance).forEach(ordered::add);
        return List.copyOf(ordered);
    }
}
