package com.sunnysuperman.mountain.repository;

import java.io.Serial;

public class StaleEntityRepositoryException extends RepositoryException {
    @Serial
    private static final long serialVersionUID = 1L;

    public StaleEntityRepositoryException() {
    }

    public StaleEntityRepositoryException(String msg) {
        super(msg);
    }
}
