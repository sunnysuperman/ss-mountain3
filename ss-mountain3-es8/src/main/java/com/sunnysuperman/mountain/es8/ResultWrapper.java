package com.sunnysuperman.mountain.es8;

import java.util.List;

public interface ResultWrapper<T, R> {
    List<R> wrap(List<T> items);
}
