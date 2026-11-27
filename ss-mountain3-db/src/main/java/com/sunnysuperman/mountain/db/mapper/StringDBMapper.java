package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Str;

public class StringDBMapper implements DBMapper<String> {
    private static final StringDBMapper INSTANCE = new StringDBMapper();

    private StringDBMapper() {
    }

    @Override
    public String map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Str.parse(doc.values().iterator().next());
    }

    public static final StringDBMapper getInstance() {
        return INSTANCE;
    }
}
