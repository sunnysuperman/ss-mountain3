package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;

class RecordProviderTest {
    @Test
    void validatesCopiedRecordComponentConstraintOnlyOnce() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            Request request = new Request(List.of(new Item(null)));
            var violations = factory.getValidator().validate(request);
            assertEquals(1, violations.size(), violations.toString());
        }
    }

    record Request(List<@Valid Item> items) {
    }

    record Item(@NotNull String code) {
    }
}
