package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

public class SessionServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public SessionServiceException() {
        super(GenericServiceError.SESSION_EXPIRES);
    }
}
