package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;
import java.util.Map;

import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.Str;

public class ServiceException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String errorMsg;

    private final String errorCode;

    private final transient Object[] errorParams;

    private final transient Map<String, Object> errorData;

    public ServiceException(String errorCode, Object... errorParams) {
        this(null, null, errorCode, errorParams);
    }

    public ServiceException(Map<String, Object> errorData, String errorCode, Object... errorParams) {
        this(null, errorData, errorCode, errorParams);
    }

    public ServiceException(ServiceErrorCode errorCode, Object... errorParams) {
        this(null, null, errorCode.code(), errorParams);
    }

    public ServiceException(Map<String, Object> errorData, ServiceErrorCode errorCode, Object... errorParams) {
        this(null, errorData, errorCode.code(), errorParams);
    }

    private ServiceException(String errorMsg, Map<String, Object> errorData, String errorCode, Object... errorParams) {
        super(errorMsg);
        this.errorMsg = errorMsg;
        this.errorCode = errorCode;
        this.errorParams = errorParams;
        this.errorData = errorData;
    }

    public static ServiceException fromConcrete(String errorCode, String errorMsg, Map<String, Object> errorData) {
        return new ServiceException(errorMsg, errorData, errorCode);
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Object[] getErrorParams() {
        return errorParams;
    }

    public Map<String, Object> getErrorData() {
        return errorData;
    }

    public String getErrorMsg() {
        return errorMsg;
    }

    @Override
    public String getMessage() {
        String msg = super.getMessage();
        if (msg == null) {
            StringBuilder msgBuf = new StringBuilder("error-code:").append(errorCode);
            if (errorParams != null && errorParams.length > 0) {
                msgBuf.append(", error-params:").append(Str.join(errorParams));
            }
            if (errorData != null) {
                msgBuf.append(", error-data:").append(Jsons.write(errorData));
            }
            msg = msgBuf.toString();
        }
        return msg;
    }
}
