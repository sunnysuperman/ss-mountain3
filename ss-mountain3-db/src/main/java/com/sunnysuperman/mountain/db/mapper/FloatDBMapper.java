package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Num;

public class FloatDBMapper implements DBMapper<Double> {
    private static final FloatDBMapper INSTANCE = new FloatDBMapper();

    private FloatDBMapper() {
    }

    @Override
    public Double map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Num.parseDouble(doc.values().iterator().next());
    }

    public static final FloatDBMapper getInstance() {
        return INSTANCE;
    }
}
