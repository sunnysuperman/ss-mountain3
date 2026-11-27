package com.sunnysuperman.mountain.httpclient;

import java.util.Map;

public class RequestOptions {
    Map<String, Object> headers;

    boolean retainPriorResponseHeaders;

    public RequestOptions setHeaders(Map<String, Object> headers) {
        this.headers = headers;
        return this;
    }

    public RequestOptions setRetainPriorResponseHeaders(boolean retainPriorResponseHeaders) {
        this.retainPriorResponseHeaders = retainPriorResponseHeaders;
        return this;
    }

    public Map<String, Object> getHeaders() {
        return headers;
    }

    public boolean isRetainPriorResponseHeaders() {
        return retainPriorResponseHeaders;
    }
}
