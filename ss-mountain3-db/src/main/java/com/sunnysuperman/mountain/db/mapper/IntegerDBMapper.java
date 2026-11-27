package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Num;

public class IntegerDBMapper implements DBMapper<Integer> {
    private static final IntegerDBMapper INSTANCE = new IntegerDBMapper();

    private IntegerDBMapper() {
    }

    @Override
    public Integer map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Num.parseInteger(doc.values().iterator().next());
    }

    public static final IntegerDBMapper getInstance() {
        return INSTANCE;
    }
}
