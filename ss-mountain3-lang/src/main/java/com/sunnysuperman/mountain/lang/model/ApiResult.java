package com.sunnysuperman.mountain.lang.model;

import java.util.Map;

import com.sunnysuperman.mountain.lang.exception.service.ServiceException;

public class ApiResult<T> {
    public static final String SUCCESS_CODE = "0";

    private String errCode = SUCCESS_CODE;

    private String errMsg;

    private Map<String, Object> errData;

    private T data;

    public ApiResult() {
        super();
    }

    public ApiResult(String errCode, T data) {
        this.errCode = errCode;
        this.data = data;
    }

    public boolean hasError() {
        return !SUCCESS_CODE.equals(errCode);
    }

    public ServiceException toServiceException() {
        return ServiceException.fromConcrete(errCode, errMsg, errData);
    }

    public String getErrCode() {
        return errCode;
    }

    public void setErrCode(String errCode) {
        this.errCode = errCode;
    }

    public String getErrMsg() {
        return errMsg;
    }

    public void setErrMsg(String errMsg) {
        this.errMsg = errMsg;
    }

    public Map<String, Object> getErrData() {
        return errData;
    }

    public void setErrData(Map<String, Object> errData) {
        this.errData = errData;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
