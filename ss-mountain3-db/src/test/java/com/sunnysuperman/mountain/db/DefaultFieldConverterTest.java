package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.sunnysuperman.mountain.db.converter.InstantMarkerConverter;
import com.sunnysuperman.mountain.db.converter.NullInstantMarkerConverter;
import com.sunnysuperman.mountain.db.converter.NullTimestampMarkerConverter;
import com.sunnysuperman.mountain.db.converter.TimestampMarkerConverter;
import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;
import com.sunnysuperman.mountain.lang.utils.Dates;
import com.sunnysuperman.mountain.repository.RepositoryException;

class DefaultFieldConverterTest {
    static Stream<Mapping> mappings() {
        return Stream.of(new Mapping("integer", "12", 12), new Mapping("longNumber", "12", 12L),
                new Mapping("bool", "true", true), new Mapping("doubleNumber", "12.5", 12.5),
                new Mapping("floatNumber", "12.5", 12.5f), new Mapping("byteNumber", "12", (byte) 12),
                new Mapping("shortNumber", "12", (short) 12), new Mapping("text", 12, "12"),
                new Mapping("decimal", "12.5", new BigDecimal("12.5")),
                new Mapping("instant", 1000L, Instant.ofEpochMilli(1000)),
                new Mapping("legacyDate", 1000L, new Date(1000)),
                new Mapping("date", "2024-02-29", LocalDate.of(2024, 2, 29)),
                new Mapping("dateTime", LocalDateTime.of(2024, 2, 29, 10, 30), LocalDateTime.of(2024, 2, 29, 10, 30)),
                new Mapping("dateTime", "2024-02-29T12:00:00Z",
                        LocalDateTime.ofInstant(Instant.parse("2024-02-29T12:00:00Z"), Dates.DEFAULT_ZONE)),
                new Mapping("enumValue", "READY", State.READY), new Mapping("code", 1, Code.READY),
                new Mapping("values", "[\"one\",\"two\"]", List.of("one", "two")));
    }

    @ParameterizedTest
    @MethodSource("mappings")
    void restoresTheDeclaredFieldType(Mapping mapping) throws NoSuchFieldException {
        Field field = Fields.class.getDeclaredField(mapping.field());
        assertEquals(mapping.expected(),
                BuiltInDefautFieldConverter.getInstance().convertToField(mapping.column(), field));
    }

    @Test
    void serializesTemporalEnumsAndStructuredValues() {
        var converter = BuiltInDefautFieldConverter.getInstance();
        Instant instant = Instant.ofEpochMilli(1234);
        assertEquals(1234L, converter.convertToColumn(instant));
        assertEquals(1234L, converter.convertToColumn(new Date(1234)));
        assertEquals("READY", converter.convertToColumn(State.READY));
        assertEquals((byte) 1, converter.convertToColumn(Code.READY));
        assertEquals("[\"one\"]", converter.convertToColumn(List.of("one")));
        BigDecimal decimal = new BigDecimal("1.25");
        assertSame(decimal, converter.convertToColumn(decimal));
        assertNull(converter.convertToColumn(null));
    }

    @Test
    void allowsSubclassesToCustomizeAllEnumConversions() throws NoSuchFieldException {
        BuiltInDefautFieldConverter converter = new BuiltInDefautFieldConverter() {
            @Override
            protected Object convertEnumToColumn(Enum<?> enumeration) {
                return "enum:" + enumeration.name();
            }

            @Override
            protected Object convertEnumToField(Object value, Class<?> type) {
                String name = value.toString().substring("enum:".length());
                for (Object constant : type.getEnumConstants()) {
                    if (constant instanceof Enum<?> enumeration && enumeration.name().equals(name)) {
                        return enumeration;
                    }
                }
                throw new IllegalArgumentException("Unknown enum value: " + name);
            }
        };

        assertEquals("enum:READY", converter.convertToColumn(State.READY));
        assertEquals("enum:READY", converter.convertToColumn(Code.READY));
        assertEquals(State.READY, converter.convertToField("enum:READY", Fields.class.getDeclaredField("enumValue")));
        assertEquals(Code.READY, converter.convertToField("enum:READY", Fields.class.getDeclaredField("code")));
    }

    @Test
    void preservesJdbcScalarTypesAndHandlesNullOrInvalidEnumColumns() throws NoSuchFieldException {
        var converter = BuiltInDefautFieldConverter.getInstance();
        List<Object> values = List.of("text", 12, 12L, true, 12.5, 12.5f, (byte) 12, (short) 12, 'c',
                LocalDate.of(2024, 2, 29), LocalDateTime.of(2024, 2, 29, 12, 0));
        for (Object value : values) {
            assertSame(value, converter.convertToColumn(value));
        }
        assertEquals(new Date(1234), converter.convertToField(1234L, Fields.class.getDeclaredField("legacyDate")));
        Field field = Fields.class.getDeclaredField("enumValue");
        assertNull(converter.convertToField(null, field));
        assertThrows(RepositoryException.class, () -> converter.convertToField("UNKNOWN", field));
    }

    @Test
    void roundTripsNullableAndSortableInstantColumns() {
        Instant instant = Instant.ofEpochMilli(1234);
        NullInstantMarkerConverter nullable = new NullInstantMarkerConverter();
        assertEquals(instant, nullable.convertToField(nullable.convertToColumn(instant, null), Instant.class, null));
        assertNull(nullable.convertToField(nullable.convertToColumn(null, null), Instant.class, null));
        InstantMarkerConverter marker = new InstantMarkerConverter();
        assertEquals(instant, marker.convertToField(marker.convertToColumn(instant, null), Instant.class, null));
        assertNull(marker.convertToField(marker.convertToColumn(null, null), Instant.class, null));
    }

    @Test
    void roundTripsNullableAndSortableTimestampColumns() {
        Long timestamp = 1234L;
        NullTimestampMarkerConverter nullable = new NullTimestampMarkerConverter();
        assertEquals(timestamp, nullable.convertToField(nullable.convertToColumn(timestamp, null), Long.class, null));
        assertNull(nullable.convertToField(nullable.convertToColumn(null, null), Long.class, null));
        TimestampMarkerConverter marker = new TimestampMarkerConverter();
        assertEquals(timestamp, marker.convertToField(marker.convertToColumn(timestamp, null), Long.class, null));
        assertNull(marker.convertToField(marker.convertToColumn(null, null), Long.class, null));
    }

    public enum State {
        READY
    }

    public enum Code implements CodeAwareEnum {
        READY;

        @Override
        public byte code() {
            return 1;
        }
    }

    record Mapping(String field, Object column, Object expected) {
    }

    static class Fields {
        public int integer;
        public long longNumber;
        public boolean bool;
        public double doubleNumber;
        public float floatNumber;
        public byte byteNumber;
        public short shortNumber;
        public String text;
        public BigDecimal decimal;
        public Instant instant;
        public Date legacyDate;
        public LocalDate date;
        public LocalDateTime dateTime;
        public State enumValue;
        public Code code;
        public List<String> values;
    }
}
