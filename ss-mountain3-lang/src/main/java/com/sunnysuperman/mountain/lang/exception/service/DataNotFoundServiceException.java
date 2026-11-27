package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

import java.util.Collections;

public class DataNotFoundServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public DataNotFoundServiceException() {
        super(GenericServiceError.DATA_NOT_FOUND);
    }

    public DataNotFoundServiceException(String message) {
        super(Collections.singletonMap("message", message), GenericServiceError.DATA_NOT_FOUND);
    }
}
