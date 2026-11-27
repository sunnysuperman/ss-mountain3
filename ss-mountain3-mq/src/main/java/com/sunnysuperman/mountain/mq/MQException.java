package com.sunnysuperman.mountain.mq;

import java.io.Serial;

public class MQException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public MQException() {
        super();
    }

    public MQException(String message) {
        super(message);
    }

    public MQException(Throwable cause) {
        super(cause);
    }

    public MQException(String message, Throwable cause) {
        super(message, cause);
    }

    public static MQException wrap(Throwable e) {
        if (e instanceof MQException matchedMQException) {
            return matchedMQException;
        }
        return new MQException(e);
    }
}
