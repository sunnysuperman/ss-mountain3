package com.sunnysuperman.mountain.test;

import java.util.List;
import java.util.Map;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.exception.service.ServiceException;
import com.sunnysuperman.mountain.lang.model.ApiResult;
import com.sunnysuperman.mountain.lang.pagination.Page;
import com.sunnysuperman.mountain.lang.pagination.PullPage;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.lang.utils.Str;

public abstract class BuiltinApiMock extends AbstractApiMock {
    @SuppressWarnings("unchecked")
    @Override
    public <T extends ApiMock> T assertOK() {
        String errorCode = getErrorCode();
        if (!ApiResult.SUCCESS_CODE.equals(errorCode)) {
            throw ServiceException.fromConcrete(errorCode, getErrorMsg(), getErrorData());
        }
        return (T) this;
    }

    public BuiltinApiMock assertError() {
        String realErrorCode = getErrorCode();
        if (realErrorCode == null || ApiResult.SUCCESS_CODE.equals(realErrorCode)) {
            throw new UnexpectedException("Expected an error code, but received " + realErrorCode);
        }
        return this;
    }

    public BuiltinApiMock assertError(String errorCode) {
        String realErrorCode = getErrorCode();
        if (realErrorCode == null || !realErrorCode.equals(errorCode)) {
            throw new UnexpectedException(
                    "assert errorCode " + errorCode + ", but real error code is " + realErrorCode);
        }
        return this;
    }

    public BuiltinApiMock assertErrorMsg(String errorMsg) {
        String actualErrorMsg = getErrorMsg();
        if (!errorMsg.equals(actualErrorMsg)) {
            throw new UnexpectedException(
                    "assert error message: " + errorMsg + ", but actual error message: " + actualErrorMsg);
        }
        return this;
    }

    public BuiltinApiMock assertError(String errorCode, String errorMsg) {
        assertError(errorCode);
        if (errorMsg != null) {
            assertErrorMsg(errorMsg);
        }
        return this;
    }

    public BuiltinApiMock asserts(boolean ok) {
        if (ok) {
            assertOK();
        } else {
            assertError();
        }
        return this;
    }

    public <T> T resultForObject(Class<T> type) {
        return readResult(type);
    }

    public String resultForString() {
        return readResult(String.class);
    }

    public Integer resultForInteger() {
        return readResult(Integer.class);
    }

    public Long resultForLong() {
        return readResult(Long.class);
    }

    public boolean resultForBoolean() {
        return readResult(Boolean.class);
    }

    public <T> List<T> resultForList(Class<T> type) {
        ApiResult<List<T>> result = Jsons.readForParametricType(getResponseBody(), ApiResult.class,
                Jsons.getReadMapper().getTypeFactory().constructParametricType(List.class, type));
        return getData(result);
    }

    public <T> Page<T> resultForPage(Class<T> type) {
        ApiResult<Page<T>> result = Jsons.readForParametricType(getResponseBody(), ApiResult.class,
                Jsons.getReadMapper().getTypeFactory().constructParametricType(Page.class, type));
        return getData(result);
    }

    public <T> PullPage<T> resultForPullPage(Class<T> type) {
        ApiResult<PullPage<T>> result = Jsons.readForParametricType(getResponseBody(), ApiResult.class,
                Jsons.getReadMapper().getTypeFactory().constructParametricType(PullPage.class, type));
        return getData(result);
    }

    public String getErrorCode() {
        Map<String, Object> ret = Jsons.readForMap(getResponseBody());
        return Str.parse(ret.get("errCode"));
    }

    public String getErrorMsg() {
        Map<String, Object> ret = Jsons.readForMap(getResponseBody());
        return Str.parse(ret.get("errMsg"));
    }

    public Map<String, Object> getErrorData() {
        Map<String, Object> ret = Jsons.readForMap(getResponseBody());
        Object errData = ret.get("errData");
        if (errData == null) {
            return Map.of();
        }
        return Jsons.readForMap(Jsons.write(errData));
    }

    private <T> T readResult(Class<T> type) {
        ApiResult<T> result = Jsons.readForParametricType(getResponseBody(), ApiResult.class,
                Jsons.getReadMapper().getTypeFactory().constructType(type));
        return getData(result);
    }

    private <T> T getData(ApiResult<T> result) {
        if (result.hasError()) {
            throw ServiceException.fromConcrete(result.getErrCode(), result.getErrMsg(), null);
        }
        return result.getData();
    }
}
