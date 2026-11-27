package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

import java.util.Collections;

public class PermissionDeniedServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public PermissionDeniedServiceException() {
        super(GenericServiceError.PERMISSION_DENIED);
    }

    public PermissionDeniedServiceException(String msg) {
        super(Collections.singletonMap("detail", msg), GenericServiceError.PERMISSION_DENIED);
    }
}
