package com.sunnysuperman.mountain.db;

import java.util.Date;

import com.sunnysuperman.mountain.lang.utils.Num;

/**
 * 处理旧版 Date 字段的兼容边界；S2143 规则豁免 只在根 POM 中针对本类配置。
 */
final class LegacyDateAdapter {
    static final Class<?> TYPE = Date.class;

    private LegacyDateAdapter() {
    }

    static Object fromColumn(Object value) {
        return new Date(Num.parseLong(value));
    }

    static Object toColumn(Object value) {
        return ((Date) value).getTime();
    }
}
