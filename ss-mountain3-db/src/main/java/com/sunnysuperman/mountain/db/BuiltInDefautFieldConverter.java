package com.sunnysuperman.mountain.db;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.UnaryOperator;

import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;
import com.sunnysuperman.mountain.lang.utils.Bool;
import com.sunnysuperman.mountain.lang.utils.Dates;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.repository.RepositoryException;

public class BuiltInDefautFieldConverter implements DefaultFieldConverter {
    private static final BuiltInDefautFieldConverter INSTANCE = new BuiltInDefautFieldConverter();

    private static final Map<Class<?>, TypeConverter> TYPE_CONVERTERS = Map
            .ofEntries(Map.entry(String.class, fieldConverter(Str::parse)),
                    Map.entry(Integer.class, fieldConverter(Num::parseInteger)),
                    Map.entry(int.class, fieldConverter(Num::parseInteger)),
                    Map.entry(Long.class, fieldConverter(Num::parseLong)),
                    Map.entry(long.class, fieldConverter(Num::parseLong)),
                    Map.entry(Boolean.class, fieldConverter(Bool::parse)),
                    Map.entry(boolean.class, fieldConverter(Bool::parse)),
                    Map.entry(Double.class, fieldConverter(Num::parseDouble)),
                    Map.entry(double.class, fieldConverter(Num::parseDouble)),
                    Map.entry(Float.class, fieldConverter(Num::parseFloat)),
                    Map.entry(float.class, fieldConverter(Num::parseFloat)),
                    Map.entry(Byte.class, fieldConverter(Num::parseByte)),
                    Map.entry(byte.class, fieldConverter(Num::parseByte)),
                    Map.entry(Short.class, fieldConverter(Num::parseShort)),
                    Map.entry(short.class, fieldConverter(Num::parseShort)),
                    Map.entry(Character.class, fieldConverter(BuiltInDefautFieldConverter::parseCharacter)),
                    Map.entry(char.class, fieldConverter(BuiltInDefautFieldConverter::parseCharacter)),
                    Map.entry(BigDecimal.class, fieldConverter(Num::parseDecimal)),
                    Map.entry(Instant.class,
                            bidirectionalConverter(Dates::parseDate, value -> ((Instant) value).toEpochMilli())),
                    Map.entry(LegacyDateAdapter.TYPE,
                            bidirectionalConverter(LegacyDateAdapter::fromColumn, LegacyDateAdapter::toColumn)),
                    Map.entry(LocalDate.class,
                            bidirectionalConverter(value -> Dates.parseDateOnly(value.toString()),
                                    UnaryOperator.identity())),
                    Map.entry(LocalDateTime.class,
                            bidirectionalConverter(
                                    value -> value instanceof LocalDateTime dateTime ? dateTime
                                            : Dates.parseDate(value).atZone(Dates.DEFAULT_ZONE).toLocalDateTime(),
                                    UnaryOperator.identity())));

    @Override
    public Object convertToColumn(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Enum<?> enumeration) {
            return convertEnumToColumn(enumeration);
        }
        TypeConverter converter = findConverter(value.getClass());
        return converter == null ? convertToColumnByDefault(value) : converter.convertToColumn(value);
    }

    @Override
    public Object convertToField(Object value, Field field) {
        if (value == null) {
            return null;
        }
        Class<?> type = field.getType();
        if (type.isEnum()) {
            return convertEnumToField(value, type);
        }
        TypeConverter converter = findConverter(type);
        return converter == null ? convertToFieldByDefault(value, field) : converter.convertToField(value, field);
    }

    public static BuiltInDefautFieldConverter getInstance() {
        return INSTANCE;
    }

    protected Object convertEnumToColumn(Enum<?> enumeration) {
        return enumeration instanceof CodeAwareEnum codeAware ? codeAware.code() : enumeration.name();
    }

    protected Object convertEnumToField(Object value, Class<?> type) {
        if (CodeAwareEnum.class.isAssignableFrom(type)) {
            return CodeAwareEnum.fromCode(type.asSubclass(CodeAwareEnum.class), Num.parseByte(value));
        }
        try {
            return type.getMethod("valueOf", String.class).invoke(null, value.toString());
        } catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException exception) {
            throw new RepositoryException(exception);
        }
    }

    protected Object convertToColumnByDefault(Object value) {
        return Jsons.write(value);
    }

    protected Object convertToFieldByDefault(Object value, Field field) {
        return Jsons.read(value.toString(), field);
    }

    private static TypeConverter fieldConverter(UnaryOperator<Object> fieldConverter) {
        return new TypeConverter() {
            @Override
            public Object convertToColumn(Object value) {
                return value;
            }

            @Override
            public Object convertToField(Object value, Field field) {
                return fieldConverter.apply(value);
            }
        };
    }

    private static TypeConverter bidirectionalConverter(UnaryOperator<Object> fieldConverter,
            UnaryOperator<Object> columnConverter) {
        return new TypeConverter() {
            @Override
            public Object convertToColumn(Object value) {
                return columnConverter.apply(value);
            }

            @Override
            public Object convertToField(Object value, Field field) {
                return fieldConverter.apply(value);
            }
        };
    }

    private static Object parseCharacter(Object value) {
        String text = value.toString();
        if (text.isEmpty()) {
            return null;
        }
        return text.charAt(0);
    }

    private static TypeConverter findConverter(Class<?> type) {
        return TYPE_CONVERTERS.get(type);
    }

    private interface TypeConverter {
        Object convertToColumn(Object value);

        Object convertToField(Object value, Field field);
    }
}
