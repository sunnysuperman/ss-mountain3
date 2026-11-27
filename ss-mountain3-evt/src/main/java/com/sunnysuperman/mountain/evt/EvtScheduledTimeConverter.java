package com.sunnysuperman.mountain.evt;

import java.util.HashMap;
import java.util.Map;

import com.sunnysuperman.mountain.db.DeserializeContext;
import com.sunnysuperman.mountain.db.FieldConverter;
import com.sunnysuperman.mountain.db.MultiColumn;
import com.sunnysuperman.mountain.db.SerializeContext;
import com.sunnysuperman.mountain.lang.id.ObjectIdGenerator;
import com.sunnysuperman.mountain.lang.id.ObjectIdGeneratorFactory;
import com.sunnysuperman.mountain.lang.pagination.MarkerUtils;
import com.sunnysuperman.mountain.lang.utils.Num;

public class EvtScheduledTimeConverter implements FieldConverter<Long> {
    private static final ObjectIdGenerator ID_GENERATOR = ObjectIdGeneratorFactory.create();

    @Override
    public Object convertToColumn(Long fieldValue, SerializeContext context) {
        Map<String, Object> columns = new HashMap<>();
        columns.put("scheduled_time", fieldValue);
        columns.put("_scheduled_time", MarkerUtils.getDateMarker(fieldValue, ID_GENERATOR.generate()));
        return new MultiColumn(columns);
    }

    @Override
    public Long convertToField(Object columnValue, Class<Long> type, DeserializeContext context) {
        return Num.parseLong(columnValue);
    }
}
