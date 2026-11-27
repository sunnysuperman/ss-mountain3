package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

public class RuntimeServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public RuntimeServiceException() {
        super(GenericServiceError.UNKNOWN_ERROR);
    }

    public RuntimeServiceException(Throwable t) {
        this();
        this.initCause(t);
    }

    public RuntimeServiceException(String s) {
        this();
        this.initCause(new RuntimeException(s));
    }
}
