package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Num;

public class DoubleDBMapper implements DBMapper<Double> {
    private static final DoubleDBMapper INSTANCE = new DoubleDBMapper();

    private DoubleDBMapper() {
    }

    @Override
    public Double map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Num.parseDouble(doc.values().iterator().next());
    }

    public static final DoubleDBMapper getInstance() {
        return INSTANCE;
    }
}
