package com.sunnysuperman.mountain.repository.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface Table {
    /**
     * 表名。
     */
    String name();

    /**
     * 表的说明。
     */
    String comment() default "";

    /**
     * 将列名转换为下划线风格。
     */
    boolean mapCamelToUnderscore() default true;

    /**
     * 可选的表索引，仅在自动建表时使用。 主键索引会自动生成， 无需为主键重复声明索引。
     */
    Index[] indexes() default {};
}
