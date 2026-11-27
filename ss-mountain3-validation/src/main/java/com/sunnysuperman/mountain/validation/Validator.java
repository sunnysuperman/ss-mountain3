package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;

import com.sunnysuperman.validation.api.exception.ValidationsException;

public interface Validator {
    void validate(Object obj, ValidationContext context) throws ValidationsException;

    /**
     * 准备不可变的约束元数据，结果必须支持并发 调用。
     */
    default Validator prepare(Annotation annotation) {
        return this;
    }
}
