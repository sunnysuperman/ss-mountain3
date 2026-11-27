package com.sunnysuperman.mountain.lang.json;

import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/** 枚举序列化器 **/
public class CodeAwareEnumSerializer extends ValueSerializer<CodeAwareEnum> {
    @Override
    public void serialize(CodeAwareEnum value, JsonGenerator gen, SerializationContext serializers)
            throws JacksonException {
        gen.writeNumber(value.code());
    }
}
