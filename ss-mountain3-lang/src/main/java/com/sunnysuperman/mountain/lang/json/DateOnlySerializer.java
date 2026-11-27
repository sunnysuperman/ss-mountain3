package com.sunnysuperman.mountain.lang.json;

import java.time.LocalDate;

import com.sunnysuperman.mountain.lang.utils.Dates;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

public class DateOnlySerializer extends ValueSerializer<LocalDate> {
    @Override
    public void serialize(LocalDate value, JsonGenerator gen, SerializationContext serializers)
            throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        gen.writeString(Dates.formatDateOnly(value));
    }
}
