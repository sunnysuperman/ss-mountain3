package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

class GetterContainerDuplicationTest {
    @Test
    void fieldAndGetterWithSameContainerAnnotationsCascadeOnce() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            assertEquals(1, factory.getValidator().validate(new Request()).size());
        }
    }

    public static final class Request {
        @NotEmpty
        private final List<@Valid Item> items = List.of(new Item());

        public List<@Valid Item> getItems() {
            return items;
        }
    }

    private static final class Item {
        @NotNull
        private String code;
    }
}
