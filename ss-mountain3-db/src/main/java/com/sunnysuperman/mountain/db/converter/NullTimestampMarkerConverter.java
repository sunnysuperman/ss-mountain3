package com.sunnysuperman.mountain.db.converter;

import com.sunnysuperman.mountain.db.DeserializeContext;
import com.sunnysuperman.mountain.db.FieldConverter;
import com.sunnysuperman.mountain.db.SerializeContext;
import com.sunnysuperman.mountain.lang.utils.Num;

public class NullTimestampMarkerConverter implements FieldConverter<Long> {
    private static final Long NIL = -1L;

    @Override
    public Object convertToColumn(Long fieldValue, SerializeContext context) {
        return fieldValue == null ? NIL : fieldValue;
    }

    @Override
    public Long convertToField(Object columnValue, Class<Long> type, DeserializeContext context) {
        if (columnValue == null) {
            return null;
        }
        Long timestamp = Num.parseLong(columnValue);
        return timestamp < 0 ? null : timestamp;
    }
}
