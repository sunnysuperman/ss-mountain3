package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

public class NeedUpgradeServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public NeedUpgradeServiceException() {
        super(GenericServiceError.NEED_TO_UPGRADE);
    }
}
