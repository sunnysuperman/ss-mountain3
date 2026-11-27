package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

public class FrequencyServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public FrequencyServiceException() {
        super(GenericServiceError.OPERATION_TOO_FREQUENT);
    }
}
