package com.sunnysuperman.mountain.lang.test.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.exception.service.ArgumentServiceException;
import com.sunnysuperman.mountain.lang.exception.service.DataNotFoundServiceException;
import com.sunnysuperman.mountain.lang.exception.service.DetailedServiceException;
import com.sunnysuperman.mountain.lang.exception.service.FrequencyServiceException;
import com.sunnysuperman.mountain.lang.exception.service.GenericServiceError;
import com.sunnysuperman.mountain.lang.exception.service.NeedUpgradeServiceException;
import com.sunnysuperman.mountain.lang.exception.service.PermissionDeniedServiceException;
import com.sunnysuperman.mountain.lang.exception.service.RuntimeServiceException;
import com.sunnysuperman.mountain.lang.exception.service.ServiceErrorCode;
import com.sunnysuperman.mountain.lang.exception.service.ServiceException;
import com.sunnysuperman.mountain.lang.exception.service.SessionServiceException;
import com.sunnysuperman.mountain.lang.model.ApiResult;
import com.sunnysuperman.mountain.lang.utils.Jsons;

class ServiceExceptionTest {
    private static final Logger LOG = LoggerFactory.getLogger(ServiceExceptionTest.class);

    @Test
    void testRuntimeServiceException() {
        try {
            throw new RuntimeServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.UNKNOWN_ERROR.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
        try {
            throw new RuntimeServiceException("未知的服务异常");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.UNKNOWN_ERROR.code()));
            assertTrue(e.getCause() instanceof RuntimeException);
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
        try {
            throw new RuntimeServiceException(new UnexpectedException("未知的服务异常"));
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.UNKNOWN_ERROR.code()));
            assertTrue(e.getCause() instanceof UnexpectedException);
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testArgumentServiceException() {
        try {
            throw new ArgumentServiceException("参数123");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.ILLEGAL_ARGUMENT.code()));
            assertTrue(e.getMessage().contains("参数123"));
            assertFalse(e.getErrorData().containsKey("msg"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
        try {
            throw new ArgumentServiceException("abc", "123");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.ILLEGAL_ARGUMENT.code()));
            assertTrue(e.getMessage().contains("abc"));
            assertTrue(e.getMessage().contains("123"));
            assertEquals("123", e.getErrorData().get("msg"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testPermissionDeniedServiceException() {
        try {
            throw new PermissionDeniedServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.PERMISSION_DENIED.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
        try {
            throw new PermissionDeniedServiceException("权限不足");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.PERMISSION_DENIED.code()));
            assertTrue(e.getMessage().contains("权限不足"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testDetailedServiceException() {
        try {
            throw new DetailedServiceException("错误的操作");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.DETAILED_MESSAGE.code()));
            assertTrue(e.getMessage().contains("错误的操作"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testSessionServiceException() {
        try {
            throw new SessionServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.SESSION_EXPIRES.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testFrequencyServiceException() {
        try {
            throw new FrequencyServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.OPERATION_TOO_FREQUENT.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testDataNotFoundServiceException() {
        try {
            throw new DataNotFoundServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.DATA_NOT_FOUND.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
        try {
            throw new DataNotFoundServiceException("用户不存在");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.DATA_NOT_FOUND.code()));
            assertTrue(e.getMessage().contains("用户不存在"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testNeedUpgradeServiceException() {
        try {
            throw new NeedUpgradeServiceException();
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:" + GenericServiceError.NEED_TO_UPGRADE.code()));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void testCustomServiceException() {
        try {
            throw new ServiceException("1000");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:1000"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }

        try {
            throw new ServiceException("1000", "123", "456");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:1000"));
            assertTrue(e.getMessage().contains("error-params:"));
            assertTrue(e.getMessage().contains("123") && e.getMessage().contains("456"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }

        try {
            throw new ServiceException(Map.of("abc", "123"), "1000");
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:1000"));
            assertTrue(e.getMessage().contains("error-data:"));
            assertTrue(e.getMessage().contains("abc") && e.getMessage().contains("123"));
            assertFalse(e.getMessage().contains("error-params:"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }

        try {
            throw new ServiceException(Map.of("abc", "123"), MyServiceErrorCode.PRODUCT_NOT_FOUND);
        } catch (ServiceException e) {
            assertTrue(e.getMessage().startsWith("error-code:PRODUCT_NOT_FOUND"));
            assertTrue(e.getMessage().contains("error-data:"));
            assertTrue(e.getMessage().contains("abc") && e.getMessage().contains("123"));
            assertFalse(e.getMessage().contains("error-params:"));
            LOG.error("[ss-mountain-lang] Expected service exception", e);
        }
    }

    @Test
    void writesServiceCodesAsJsonStrings() {
        var success = new ApiResult<String>();
        assertFalse(success.hasError());
        assertEquals("0", Jsons.readForMap(Jsons.write(success)).get("errCode"));

        var error = new ApiResult<String>();
        error.setErrCode(MyServiceErrorCode.PRODUCT_NOT_FOUND.code());
        assertTrue(error.hasError());
        assertEquals("PRODUCT_NOT_FOUND", Jsons.readForMap(Jsons.write(error)).get("errCode"));
        assertEquals("PRODUCT_NOT_FOUND", error.toServiceException().getErrorCode());
    }

    @Test
    void classifiesStringErrorCodesUsingReservedNumericRange() {
        assertTrue(GenericServiceError.isGenericErrorCode(GenericServiceError.UNKNOWN_ERROR.code()));
        assertTrue(GenericServiceError.isGenericErrorCode("99"));
        assertTrue(GenericServiceError.isGenericErrorCode("01"));
        assertFalse(GenericServiceError.isGenericErrorCode("0"));
        assertFalse(GenericServiceError.isGenericErrorCode("00"));
        assertFalse(GenericServiceError.isGenericErrorCode("001"));
        assertFalse(GenericServiceError.isGenericErrorCode("100"));
        assertFalse(GenericServiceError.isGenericErrorCode("+1"));
        assertFalse(GenericServiceError.isGenericErrorCode("-1"));
        assertFalse(GenericServiceError.isGenericErrorCode(" 1"));
        assertFalse(GenericServiceError.isGenericErrorCode("1 "));
        assertFalse(GenericServiceError.isGenericErrorCode("1."));
        assertFalse(GenericServiceError.isGenericErrorCode("９９"));
        assertFalse(GenericServiceError.isGenericErrorCode("PRODUCT_NOT_FOUND"));
        assertFalse(GenericServiceError.isGenericErrorCode(""));
        assertFalse(GenericServiceError.isGenericErrorCode(null));
    }

    public enum MyServiceErrorCode implements ServiceErrorCode {
        PRODUCT_NOT_FOUND("PRODUCT_NOT_FOUND");

        private final String code;

        private MyServiceErrorCode(String code) {
            this.code = code;
        }

        @Override
        public String code() {
            return code;
        }
    }
}
