package com.sunnysuperman.mountain.db.mapper;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

import com.sunnysuperman.mountain.lang.utils.Str;

public class CamelizedMapDBMapper implements DBMapper<Map<String, Object>> {
    private static final CamelizedMapDBMapper INSTANCE = new CamelizedMapDBMapper();

    private CamelizedMapDBMapper() {
    }

    @Override
    public Map<String, Object> map(Map<String, Object> row) {
        Map<String, Object> doc = new HashMap<>();
        for (Entry<String, Object> entry : row.entrySet()) {
            doc.put(Str.underline2Camel(entry.getKey()), entry.getValue());
        }
        return doc;
    }

    public static CamelizedMapDBMapper getInstance() {
        return INSTANCE;
    }
}
