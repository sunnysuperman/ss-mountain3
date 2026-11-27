package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

public class MapDBMapper implements DBMapper<Map<String, Object>> {
    private static final MapDBMapper INSTANCE = new MapDBMapper();

    private MapDBMapper() {
    }

    @Override
    public Map<String, Object> map(Map<String, Object> row) {
        return row;
    }

    public static MapDBMapper getInstance() {
        return INSTANCE;
    }
}
