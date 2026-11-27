package com.sunnysuperman.mountain.lang.json;

import java.time.LocalDate;

import com.sunnysuperman.mountain.lang.utils.Dates;
import com.sunnysuperman.mountain.lang.utils.Str;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

public class DateOnlyDeserializer extends ValueDeserializer<LocalDate> {
    @Override
    public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        String s = p.getValueAsString();
        if (Str.isEmpty(s)) {
            return null;
        }
        return Dates.parseDateOnly(s);
    }
}
