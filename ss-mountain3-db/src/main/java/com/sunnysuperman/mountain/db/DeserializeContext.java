package com.sunnysuperman.mountain.db;

import java.util.Map;

public interface DeserializeContext {
    Object getColumn(String name);

    Map<String, Object> getColumns();

    DefaultFieldConverter getDefaultFieldConverter();
}
