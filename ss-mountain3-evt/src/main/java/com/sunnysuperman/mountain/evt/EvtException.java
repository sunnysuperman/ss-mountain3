package com.sunnysuperman.mountain.evt;

import java.io.Serial;

public class EvtException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public EvtException() {
        super();
    }

    public EvtException(String message) {
        super(message);
    }

    public EvtException(Throwable cause) {
        super(cause);
    }

    public EvtException(String message, Throwable cause) {
        super(message, cause);
    }

    public EvtException(Evt evt, Throwable cause) {
        super("Consume event failed: " + evt.getClass().getCanonicalName() + "/" + evt.getId(), cause);
    }
}
