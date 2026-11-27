package com.sunnysuperman.mountain.cache;

import java.io.Serial;

public class CacheException extends Exception {
    @Serial
    private static final long serialVersionUID = 1L;

    public CacheException(String message, Throwable cause) {
        super(message, cause);
    }

    public CacheException(String message) {
        super(message);
    }

    public CacheException(Throwable cause) {
        super(cause);
    }
}
