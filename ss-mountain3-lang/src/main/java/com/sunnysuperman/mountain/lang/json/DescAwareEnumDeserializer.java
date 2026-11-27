package com.sunnysuperman.mountain.lang.json;

import java.lang.reflect.InvocationTargetException;

import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;
import com.sunnysuperman.mountain.lang.enums.DescAwareEnum;
import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/** 带描述枚举反序列化器 **/
public final class DescAwareEnumDeserializer extends ValueDeserializer<DescAwareEnum> {
    private Class<? extends DescAwareEnum> enumClass;

    public DescAwareEnumDeserializer() {
        super();
    }

    public DescAwareEnumDeserializer(Class<? extends DescAwareEnum> enumClass) {
        super();
        this.enumClass = enumClass;
    }

    @Override
    public DescAwareEnum deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        JsonNode node = ctxt.readTree(p);
        int code;
        if (node.canConvertToInt()) {
            code = node.asInt();
        } else if (node.isString()) {
            // 有时候客户端传过来的是字面量
            String literal = node.asString();
            if (Str.isEmpty(literal)) {
                return null;
            }
            if (!Str.isNumeric(literal)) {
                try {
                    return (DescAwareEnum) enumClass.getMethod("valueOf", String.class).invoke(null, literal);
                } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException
                        | NoSuchMethodException | SecurityException e) {
                    throw new UnexpectedException(e);
                }
            }
            code = Num.parseByte(literal);
        } else {
            JsonNode codeNode = node.get("code");
            if (codeNode == null) {
                return null;
            }
            code = codeNode.asInt();
        }
        return CodeAwareEnum.fromCode(enumClass, (byte) code);
    }

    @Override
    public ValueDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property)
            throws DatabindException {
        @SuppressWarnings("unchecked")
        Class<? extends DescAwareEnum> clazz = (Class<? extends DescAwareEnum>) ctxt.getContextualType().getRawClass();
        return new DescAwareEnumDeserializer(clazz);
    }
}
