package com.sunnysuperman.mountain.validation;

import jakarta.validation.Configuration;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.spi.BootstrapState;
import jakarta.validation.spi.ConfigurationState;
import jakarta.validation.spi.ValidationProvider;

/** 以 Mountain 校验引擎作为 Jakarta Validation 启动入口。 */
public final class MountainValidationProvider implements ValidationProvider<MountainConfiguration> {
    @Override
    public MountainConfiguration createSpecializedConfiguration(BootstrapState state) {
        return new MountainConfiguration(this);
    }

    @Override
    public Configuration<?> createGenericConfiguration(BootstrapState state) {
        return new MountainConfiguration(this);
    }

    @Override
    public ValidatorFactory buildValidatorFactory(ConfigurationState state) {
        return new MountainValidatorFactory(state);
    }
}
