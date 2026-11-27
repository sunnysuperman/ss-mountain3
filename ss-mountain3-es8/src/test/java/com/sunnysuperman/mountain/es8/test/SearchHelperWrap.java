package com.sunnysuperman.mountain.es8.test;

import com.sunnysuperman.mountain.es8.SearchHelper;
import com.sunnysuperman.mountain.lang.utils.ProcessUtil;

public class SearchHelperWrap {
    SearchHelper helper;

    public long countAll(Class<?> clazz) {
        return helper.countAll(clazz);
    }

    public void deleteAll(Class<?> clazz) {
        helper.deleteAll(clazz);
        while (countAll(clazz) != 0) {
            ProcessUtil.sleep(1000);
        }
    }

    public SearchHelper getHelper() {
        return helper;
    }
}
