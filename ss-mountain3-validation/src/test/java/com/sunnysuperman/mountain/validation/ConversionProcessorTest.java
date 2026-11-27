package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.validation.api.Conversion;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.EmptyToNull;
import com.sunnysuperman.validation.api.NullToEmpty;
import com.sunnysuperman.validation.api.SetNull;
import com.sunnysuperman.validation.api.TrimToEmpty;
import com.sunnysuperman.validation.api.TrimToNull;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;

class ConversionProcessorTest {
    @Test
    void normalizesRecordElementsBeforeStandardValidation() {
        Request original = new Request(List.of(new Item(" \t ")));
        Request normalized = ConversionProcessor.process(original);

        assertNotSame(original, normalized);
        assertEquals(" \t ", original.items().getFirst().code());
        assertNull(normalized.items().getFirst().code());
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(normalized);
            assertEquals(1, violations.size());
            String path = violations.iterator().next().getPropertyPath().toString();
            assertTrue(path.startsWith("items[0]") && path.endsWith(".code"), path);
        }
    }

    @Test
    void convertsMutableBeanWithoutUsingConstraintValidation() {
        MutableInput input = new MutableInput();
        input.setCode("");

        ConversionProcessor.process(input);

        assertNull(input.getCode());
    }

    @Test
    void convertsAllFiveAnnotationsOnRecordComponents() {
        Conversions original = new Conversions(42, null, "\u2003", "", "\u2003ready\u2003");

        Conversions converted = ConversionProcessor.process(original);

        assertNotSame(original, converted);
        assertNull(converted.serverId());
        assertEquals("", converted.name());
        assertEquals("", converted.display());
        assertNull(converted.optional());
        assertEquals("ready", converted.code());
    }

    @Test
    void setNullAlsoConvertsNonStringMethodParameters() throws NoSuchFieldException {
        var annotations = Conversions.class.getDeclaredField("serverId").getAnnotations();
        assertNull(ConversionProcessor.processParameter(42, annotations));
    }

    @Test
    void usesConverterRegisteredByApplication() {
        CustomConversion converted = ConversionProcessor.process(new CustomConversion("123"));
        assertEquals("SKU-123", converted.code());
    }

    public static final class PrefixConverter implements Converter<Prefix, String> {
        @Override
        public Class<Prefix> annotationType() {
            return Prefix.class;
        }

        @Override
        public Class<String> valueType() {
            return String.class;
        }

        @Override
        public String convert(String value, Prefix annotation) {
            return value == null ? null : annotation.value() + value;
        }
    }

    @Target({ ElementType.FIELD, ElementType.PARAMETER })
    @Retention(RetentionPolicy.RUNTIME)
    @Conversion
    @interface Prefix {
        String value();
    }

    record CustomConversion(@Prefix("SKU-") String code) {
    }

    record Request(List<@Valid Item> items) {
    }

    record Item(@TrimToNull @NotNull String code) {
    }

    record Conversions(@SetNull Integer serverId, @NullToEmpty String name, @TrimToEmpty String display,
            @EmptyToNull String optional, @TrimToNull String code) {
    }

    static class MutableInput {
        @EmptyToNull
        private String code;

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }
}
