package com.sunnysuperman.mountain.job;

import java.io.Serial;

public class JobException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public JobException() {
        super();
    }

    public JobException(String message) {
        super(message);
    }

    public JobException(Throwable cause) {
        super(cause);
    }

    public JobException(String message, Throwable cause) {
        super(message, cause);
    }
}
