package com.sunnysuperman.mountain.db.mapper;

import java.math.BigDecimal;
import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Num;

public class DecimalDBMapper implements DBMapper<BigDecimal> {
    private static final DecimalDBMapper INSTANCE = new DecimalDBMapper();

    private DecimalDBMapper() {
    }

    @Override
    public BigDecimal map(Map<String, Object> doc) {
        if (doc.isEmpty()) {
            return null;
        }
        return Num.parseDecimal(doc.values().iterator().next());
    }

    public static final DecimalDBMapper getInstance() {
        return INSTANCE;
    }
}
