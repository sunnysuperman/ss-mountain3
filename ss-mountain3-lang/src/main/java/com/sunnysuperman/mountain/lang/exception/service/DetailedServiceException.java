package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

public class DetailedServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String detailedErrorMsg;

    public DetailedServiceException(String errorMsg) {
        super(GenericServiceError.DETAILED_MESSAGE, errorMsg);
        this.detailedErrorMsg = errorMsg;
    }

    public String getDetailedErrorMsg() {
        return detailedErrorMsg;
    }
}
