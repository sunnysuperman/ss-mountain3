package com.sunnysuperman.mountain.locale;

import java.util.Set;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.exception.service.RuntimeServiceException;
import com.sunnysuperman.mountain.lang.exception.service.ServiceErrorCode;
import com.sunnysuperman.mountain.lang.exception.service.ServiceException;
import com.sunnysuperman.mountain.lang.utils.Types;

public class ErrorLocaleBundle {
    private static final RuntimeServiceException DEFAULT_EXCEPTION = new RuntimeServiceException();

    private final LocaleBundles localeBundles;

    public ErrorLocaleBundle(LocaleBundles localeBundles) {
        this.localeBundles = localeBundles;
    }

    public void validate(String[] packages) {
        Set<Class<?>> types = Types.findSubTypesOf(packages, ServiceErrorCode.class);
        for (Class<?> type : types) {
            @SuppressWarnings("unchecked")
            Class<ServiceErrorCode> errType = (Class<ServiceErrorCode>) type;
            ServiceErrorCode[] codes = errType.getEnumConstants();
            for (ServiceErrorCode code : codes) {
                String key = "err." + code.code();
                if (!localeBundles.containsKey(key)) {
                    throw new UnexpectedException("No string configured: " + key);
                }
            }
        }
    }

    public String getErrorMsg(ServiceException se, String locale) {
        if (se.getErrorMsg() != null) {
            return se.getErrorMsg();
        }
        return localeBundles.getWithArrayParams(locale, "err." + se.getErrorCode(), se.getErrorParams());
    }

    public String getErrorMsg(Throwable e, String locale) {
        ServiceException se;
        if (e instanceof ServiceException matchedServiceException) {
            se = matchedServiceException;
        } else {
            se = DEFAULT_EXCEPTION;
        }
        return getErrorMsg(se, locale);
    }

    public String getErrorMsg(Throwable e) {
        return getErrorMsg(e, null);
    }

    public String getErrorMsg(ServiceException se) {
        return getErrorMsg(se, null);
    }
}
