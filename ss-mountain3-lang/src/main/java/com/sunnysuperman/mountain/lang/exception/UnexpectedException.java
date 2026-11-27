package com.sunnysuperman.mountain.lang.exception;

import java.io.Serial;

public class UnexpectedException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public UnexpectedException() {
        super();
    }

    public UnexpectedException(String message, Throwable cause) {
        super(message, cause);
    }

    public UnexpectedException(String message) {
        super(message);
    }

    public UnexpectedException(Throwable cause) {
        super(cause);
    }
}
