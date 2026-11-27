package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

public class ObjectDBMapper implements DBMapper<Object> {
    private static final ObjectDBMapper INSTANCE = new ObjectDBMapper();

    private ObjectDBMapper() {
    }

    @Override
    public Object map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return doc.values().iterator().next();
    }

    public static final ObjectDBMapper getInstance() {
        return INSTANCE;
    }
}
