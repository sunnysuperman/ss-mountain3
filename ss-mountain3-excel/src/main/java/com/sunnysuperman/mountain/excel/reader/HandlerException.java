package com.sunnysuperman.mountain.excel.reader;

import java.io.Serial;

public class HandlerException extends Exception {
    @Serial
    private static final long serialVersionUID = 1L;

    public HandlerException() {
        super();
    }

    public HandlerException(String message, Throwable cause) {
        super(message, cause);
    }

    public HandlerException(String message) {
        super(message);
    }

    public HandlerException(Throwable cause) {
        super(cause);
    }
}
