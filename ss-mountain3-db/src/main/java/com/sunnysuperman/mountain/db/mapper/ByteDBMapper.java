package com.sunnysuperman.mountain.db.mapper;

import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Num;

public class ByteDBMapper implements DBMapper<Byte> {
    private static final ByteDBMapper INSTANCE = new ByteDBMapper();

    private ByteDBMapper() {
    }

    @Override
    public Byte map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Num.parseByte(doc.values().iterator().next());
    }

    public static final ByteDBMapper getInstance() {
        return INSTANCE;
    }
}
