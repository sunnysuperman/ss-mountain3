package com.sunnysuperman.mountain.lang.json;

import com.sunnysuperman.mountain.lang.enums.DescAwareEnum;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/** 带描述枚举序列化器 **/
public class DescAwareEnumSerializer extends ValueSerializer<DescAwareEnum> {
    @Override
    public void serialize(DescAwareEnum value, JsonGenerator gen, SerializationContext serializers)
            throws JacksonException {
        gen.writeStartObject();
        gen.writeNumberProperty("code", value.code());
        gen.writeStringProperty("desc", value.description());
        gen.writeEndObject();
    }
}
