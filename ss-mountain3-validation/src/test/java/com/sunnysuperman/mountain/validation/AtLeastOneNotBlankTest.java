package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.hibernate.validator.HibernateValidator;
import org.junit.jupiter.api.Test;

import com.sunnysuperman.validation.api.AtLeastOneNotBlank;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class AtLeastOneNotBlankTest {
    @Test
    void validatesIndependentFieldGroupsWithBothProviders() {
        try (var mountain = Validation.byProvider(MountainValidationProvider.class).configure().buildValidatorFactory();
                var hibernate = Validation.byProvider(HibernateValidator.class).configure().buildValidatorFactory()) {
            for (Validator validator : new Validator[] { mountain.getValidator(), hibernate.getValidator() }) {
                assertEquals(2, validator.validate(new Request(null, null, null, null)).size());
                assertEquals(0, validator.validate(new Request(null, "SKU-1", null, "AREA-1")).size());
                assertEquals(1, validator.validate(new Request(null, "  ", null, "AREA-1")).size());
            }
        }
    }

    @AtLeastOneNotBlank(fields = { "spuCode", "skuCode" })
    @AtLeastOneNotBlank(fields = { "regionCode", "areaCode" })
    record Request(String spuCode, String skuCode, String regionCode, String areaCode) {
    }
}
