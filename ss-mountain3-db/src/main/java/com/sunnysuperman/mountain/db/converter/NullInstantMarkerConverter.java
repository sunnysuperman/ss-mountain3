package com.sunnysuperman.mountain.db.converter;

import java.time.Instant;

import com.sunnysuperman.mountain.db.DeserializeContext;
import com.sunnysuperman.mountain.db.FieldConverter;
import com.sunnysuperman.mountain.db.SerializeContext;
import com.sunnysuperman.mountain.lang.utils.Num;

public class NullInstantMarkerConverter implements FieldConverter<Instant> {
    private static final Long NIL = -1L;

    @Override
    public Object convertToColumn(Instant fieldValue, SerializeContext context) {
        return fieldValue == null ? NIL : fieldValue.toEpochMilli();
    }

    @Override
    public Instant convertToField(Object columnValue, Class<Instant> type, DeserializeContext context) {
        if (columnValue == null) {
            return null;
        }
        Long timestamp = Num.parseLong(columnValue);
        if (timestamp < 0) {
            return null;
        }
        return Instant.ofEpochMilli(timestamp);
    }
}
