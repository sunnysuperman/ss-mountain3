package com.sunnysuperman.mountain.lang.exception.service;

import java.io.Serial;

import com.sunnysuperman.mountain.lang.utils.Colls;
import com.sunnysuperman.mountain.lang.utils.Str;

public class ArgumentServiceException extends ServiceException {
    @Serial
    private static final long serialVersionUID = 1L;

    public ArgumentServiceException(String key, Object msg) {
        super(msg == null ? Colls.arrayAsMap("key", key) : Colls.arrayAsMap("key", key, "msg", msg),
                GenericServiceError.ILLEGAL_ARGUMENT);
    }

    public ArgumentServiceException(String key) {
        this(key, null);
    }

    public static ArgumentServiceException wrapChild(ArgumentServiceException e, String key) {
        String childKey = e.getErrorData().get("key").toString();
        return new ArgumentServiceException(key + "." + childKey, e.getErrorData().get("msg"));
    }

    public String getArgumentErrorKey() {
        return Str.parse(getErrorData().get("key"));
    }
}
