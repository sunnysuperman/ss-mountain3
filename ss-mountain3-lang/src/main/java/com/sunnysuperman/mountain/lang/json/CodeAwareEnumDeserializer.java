package com.sunnysuperman.mountain.lang.json;

import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/** 枚举反序列化器 **/
public final class CodeAwareEnumDeserializer extends ValueDeserializer<CodeAwareEnum> {
    private Class<? extends CodeAwareEnum> enumClass;

    public CodeAwareEnumDeserializer() {
        super();
    }

    public CodeAwareEnumDeserializer(Class<? extends CodeAwareEnum> enumClass) {
        super();
        this.enumClass = enumClass;
    }

    @Override
    public CodeAwareEnum deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        JsonNode node = ctxt.readTree(p);
        int code;
        if (node.canConvertToInt()) {
            code = node.asInt();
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
        Class<? extends CodeAwareEnum> clazz = (Class<? extends CodeAwareEnum>) ctxt.getContextualType().getRawClass();
        return new CodeAwareEnumDeserializer(clazz);
    }
}
