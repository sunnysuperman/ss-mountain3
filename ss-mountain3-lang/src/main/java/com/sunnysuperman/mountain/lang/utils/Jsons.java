package com.sunnysuperman.mountain.lang.utils;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdScalarSerializer;

public final class Jsons {
    private static final ObjectMapper READ_MAPPER;

    private static final ObjectMapper WRITE_MAPPER;

    private static final Map<Class<?>, ObjectReader> OBJECT_READERS = new ConcurrentHashMap<>();

    private static final Map<Class<?>, ObjectReader> LIST_READERS = new ConcurrentHashMap<>();

    private static final Map<Class<?>, ObjectReader> ARRAY_READERS = new ConcurrentHashMap<>();

    private static final Map<Field, ObjectReader> FIELD_READERS = new ConcurrentHashMap<>();

    private static final ObjectReader MAP_READER;

    private static final ObjectReader MAP_LIST_READER;

    private static final byte[] NULL_BYTE_ARRAY = null;

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    static {
        READ_MAPPER = getReadMapper();
        WRITE_MAPPER = getWriteMapper();
        MAP_READER = READ_MAPPER.readerFor(new TypeReference<Map<String, Object>>() {
        });
        MAP_LIST_READER = READ_MAPPER.readerFor(new TypeReference<List<Map<String, Object>>>() {
        });
    }

    private Jsons() {
    }

    public static String write(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return WRITE_MAPPER.writeValueAsString(obj);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static byte[] writeAsBytes(Object obj) {
        if (obj == null) {
            return NULL_BYTE_ARRAY;
        }
        try {
            return WRITE_MAPPER.writeValueAsBytes(obj);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T read(byte[] bytes, Class<T> type) {
        try {
            return getObjectReader(type).readValue(bytes);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T read(String s, Class<T> type) {
        try {
            return getObjectReader(type).readValue(s);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T read(String s, TypeReference<T> ref) {
        try {
            return READ_MAPPER.readValue(s, ref);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T read(String s, JavaType javaType) {
        try {
            return READ_MAPPER.readValue(s, javaType);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static Object read(String s, Field field) {
        try {
            ObjectReader reader = FIELD_READERS.computeIfAbsent(field, f -> {
                JavaType javaType = READ_MAPPER.getTypeFactory().constructType(f.getGenericType());
                return READ_MAPPER.readerFor(javaType);
            });
            return reader.readValue(s);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> List<T> readForList(byte[] bytes, Class<T> type) {
        try {
            return getListReader(type).readValue(bytes);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> List<T> readForList(String s, Class<T> type) {
        try {
            return getListReader(type).readValue(s);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T[] readForArray(String s, Class<T> type) {
        try {
            ObjectReader reader = ARRAY_READERS.computeIfAbsent(type, _ -> READ_MAPPER.readerForArrayOf(type));
            return reader.readValue(s);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> Set<T> readForSet(String s, Class<T> type) {
        List<T> list = readForList(s, type);
        return new HashSet<>(list);
    }

    public static Map<String, Object> readForMap(String s) {
        try {
            return MAP_READER.readValue(s);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static List<Map<String, Object>> readForMapList(String json) {
        try {
            return MAP_LIST_READER.readValue(json);
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static <T> T readForParametricType(String s, Class<?> parametrized, JavaType... parameterClasses) {
        try {
            return READ_MAPPER.readValue(s,
                    READ_MAPPER.getTypeFactory().constructParametricType(parametrized, parameterClasses));
        } catch (JacksonException e) {
            throw new UnexpectedException(e);
        }
    }

    public static ObjectReader getReader(TypeReference<?> type) {
        return READ_MAPPER.readerFor(type);
    }

    public static ObjectReader getReader(JavaType javaType) {
        return READ_MAPPER.readerFor(javaType);
    }

    public static ObjectReader getReader(Class<?> parametrized, Class<?>... parameterClasses) {
        return READ_MAPPER
                .readerFor(READ_MAPPER.getTypeFactory().constructParametricType(parametrized, parameterClasses));
    }

    public static ObjectReader getReader(Class<?> parametrized, JavaType... parameterClasses) {
        return READ_MAPPER
                .readerFor(READ_MAPPER.getTypeFactory().constructParametricType(parametrized, parameterClasses));
    }

    public static Map<String, Object> object2Map(Object object) {
        return READ_MAPPER.convertValue(object, MAP_TYPE);
    }

    public static <T> T map2Object(Map<String, Object> map, Class<T> type) {
        return READ_MAPPER.convertValue(map, type);
    }

    public static ObjectMapper getWriteMapper() {
        JsonFormat.Value epochMillis = JsonFormat.Value.forShape(JsonFormat.Shape.NUMBER_INT);
        SimpleModule module = new SimpleModule().addSerializer(new LocalDateTimeMillisSerializer());
        return JsonMapper.builder().addModule(module).withConfigOverride(Date.class, c -> c.setFormat(epochMillis))
                .withConfigOverride(Instant.class, c -> c.setFormat(epochMillis)).changeDefaultPropertyInclusion(
                        v -> v.withValueInclusion(Include.NON_NULL).withContentInclusion(Include.NON_NULL))
                .build();
    }

    public static ObjectMapper getReadMapper() {
        SimpleModule module = new SimpleModule().addDeserializer(LocalDateTime.class,
                new LocalDateTimeMillisDeserializer(LocalDateTimeDeserializer.INSTANCE));
        return JsonMapper.builder().addModule(module)
                .withConfigOverride(Instant.class,
                        c -> c.setFormat(JsonFormat.Value.empty()
                                .withoutFeature(JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)))
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    }

    private static ObjectReader getObjectReader(Class<?> type) {
        return OBJECT_READERS.computeIfAbsent(type, _ -> READ_MAPPER.readerFor(type));
    }

    private static ObjectReader getListReader(Class<?> type) {
        return LIST_READERS.computeIfAbsent(type, _ -> READ_MAPPER.readerForListOf(type));
    }

    private static final class LocalDateTimeMillisSerializer extends StdScalarSerializer<LocalDateTime> {
        private LocalDateTimeMillisSerializer() {
            super(LocalDateTime.class);
        }

        @Override
        public void serialize(LocalDateTime value, JsonGenerator generator, SerializationContext context) {
            generator.writeNumber(value.atZone(Dates.DEFAULT_ZONE).toInstant().toEpochMilli());
        }

        @Override
        public ValueSerializer<?> createContextual(SerializationContext context, BeanProperty property) {
            JsonFormat.Value format = findFormatOverrides(context, property, LocalDateTime.class);
            if (format.hasPattern() || format.getShape() == JsonFormat.Shape.STRING
                    || format.getShape() == JsonFormat.Shape.ARRAY) {
                return LocalDateTimeSerializer.INSTANCE.createContextual(context, property);
            }
            return this;
        }
    }

    private static final class LocalDateTimeMillisDeserializer extends StdDeserializer<LocalDateTime> {
        private final ValueDeserializer<?> fallback;

        private LocalDateTimeMillisDeserializer(ValueDeserializer<?> fallback) {
            super(LocalDateTime.class);
            this.fallback = fallback;
        }

        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) {
            if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return LocalDateTime.ofInstant(Instant.ofEpochMilli(parser.getLongValue()), Dates.DEFAULT_ZONE);
            }
            return LocalDateTime.class.cast(fallback.deserialize(parser, context));
        }

        @Override
        public ValueDeserializer<?> createContextual(DeserializationContext context, BeanProperty property) {
            ValueDeserializer<?> contextual = fallback.createContextual(context, property);
            return contextual == fallback ? this : new LocalDateTimeMillisDeserializer(contextual);
        }
    }
}
