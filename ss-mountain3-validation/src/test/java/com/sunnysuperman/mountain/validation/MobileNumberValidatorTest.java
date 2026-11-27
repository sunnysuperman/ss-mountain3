package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.hibernate.validator.HibernateValidator;
import org.junit.jupiter.api.Test;

import com.sunnysuperman.validation.api.MobileNumber;

import jakarta.validation.Validation;

class MobileNumberValidatorTest {
    private static final String SAMPLE_CN_NUMBER = "138" + "0".repeat(4) + "5678";

    @Test
    void jakartaProvidersValidateTheSameMobileNumberConstraint() {
        try (var mountain = Validation.byProvider(MountainValidationProvider.class).configure().buildValidatorFactory();
                var hibernate = Validation.byProvider(HibernateValidator.class).configure().buildValidatorFactory()) {
            Annotations value = new Annotations();
            value.required = "86-" + SAMPLE_CN_NUMBER;
            assertTrue(mountain.getValidator().validate(value).isEmpty());
            assertTrue(hibernate.getValidator().validate(value).isEmpty());
            value.required = "bad-number";
            assertFalse(mountain.getValidator().validate(value).isEmpty());
            assertFalse(hibernate.getValidator().validate(value).isEmpty());
            value.required = null;
            assertFalse(mountain.getValidator().validate(value).isEmpty());
            assertFalse(hibernate.getValidator().validate(value).isEmpty());
        }
    }

    @Test
    void conversionPrecedesJakartaValidation() {
        MobileRecord value = ConversionProcessor.process(new MobileRecord("86-" + SAMPLE_CN_NUMBER, ""));
        assertEquals(SAMPLE_CN_NUMBER, value.required());
        assertNull(value.optional());
    }

    static class Annotations {
        @MobileNumber
        String required;

        @MobileNumber(allowEmpty = true)
        String optional;
    }

    record MobileRecord(@MobileNumber String required, @MobileNumber(allowEmpty = true) String optional) {
    }
}
