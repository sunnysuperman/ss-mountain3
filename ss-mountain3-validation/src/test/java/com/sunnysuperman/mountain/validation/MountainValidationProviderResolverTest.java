package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.hibernate.validator.HibernateValidator;
import org.junit.jupiter.api.Test;

import jakarta.validation.Configuration;
import jakarta.validation.ValidationException;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.spi.BootstrapState;
import jakarta.validation.spi.ConfigurationState;
import jakarta.validation.spi.ValidationProvider;

class MountainValidationProviderResolverTest {
    @Test
    void mountainIsFallbackWhenItIsTheOnlyProvider() {
        var resolver = new MountainValidationProviderResolver(List.of(new MountainValidationProvider()));

        assertEquals(MountainValidationProvider.class, resolver.getValidationProviders().getFirst().getClass());
    }

    @Test
    void oneExternalProviderTakesPrecedenceRegardlessOfServiceOrder() {
        var resolver = new MountainValidationProviderResolver(
                List.of(new MountainValidationProvider(), new HibernateValidator()));

        assertEquals(HibernateValidator.class, resolver.getValidationProviders().getFirst().getClass());
        assertEquals(MountainValidationProvider.class, resolver.getValidationProviders().get(1).getClass());
    }

    @Test
    void multipleExternalProvidersRequireAnExplicitResolver() {
        List<ValidationProvider<?>> providers = List.of(new MountainValidationProvider(), new HibernateValidator(),
                new OtherProvider());
        ValidationException exception = assertThrows(ValidationException.class,
                () -> new MountainValidationProviderResolver(providers));

        assertTrue(exception.getMessage().contains(OtherProvider.class.getName()));
    }

    private static final class OtherProvider implements ValidationProvider<MountainConfiguration> {
        @Override
        public MountainConfiguration createSpecializedConfiguration(BootstrapState state) {
            return null;
        }

        @Override
        public Configuration<?> createGenericConfiguration(BootstrapState state) {
            return null;
        }

        @Override
        public ValidatorFactory buildValidatorFactory(ConfigurationState state) {
            return null;
        }
    }
}
