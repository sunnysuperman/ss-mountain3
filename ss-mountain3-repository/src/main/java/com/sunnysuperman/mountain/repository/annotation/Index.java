package com.sunnysuperman.mountain.repository.annotation;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

@Target(TYPE)
@Retention(RUNTIME)
public @interface Index {
    /**
     * 可选的索引名，默认由提供方生成。
     */
    String name() default "";

    /**
     * 必填的索引列名，按声明顺序排列。
     */
    String[] columns();

    /**
     * 可选，是否为唯一索引。
     */
    boolean unique() default false;
}
