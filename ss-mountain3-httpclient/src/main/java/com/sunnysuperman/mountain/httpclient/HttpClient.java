package com.sunnysuperman.mountain.httpclient;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;

import okhttp3.Authenticator;
import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 *
 * Thread-safe http client
 *
 **/
public class HttpClient implements AutoCloseable {
    private static final HttpDownloadOptions DEFAULT_DOWNLOAD_OPTIONS = new HttpDownloadOptions();

    private static final RequestOptions DEFAULT_REQUEST_OPTIONS = new RequestOptions();

    private static final byte[] EMPTY = new byte[0];

    private static final String CONTENT_TYPE_JSON = "application/json";

    private static final String CONTENT_TYPE_STREAM = "application/octet-stream";

    private int connectTimeout = 15;

    private int readTimeout = 20;

    private boolean followRedirects = true;

    private final ConnectionPoolHolder connectionPool;

    private Proxy proxy;

    private Authenticator proxyAuthenticator;

    private OkHttpClient client;

    private volatile boolean destroyed;

    public HttpClient(int maxIdleConnections, long keepAliveDuration) {
        super();
        this.connectionPool = new ConnectionPoolHolder(maxIdleConnections, keepAliveDuration);
    }

    public HttpClient(int maxIdleConnections) {
        this(maxIdleConnections, 50);
    }

    public HttpClient(ConnectionPoolHolder connectionPool) {
        super();
        this.connectionPool = Objects.requireNonNull(connectionPool);
    }

    public HttpClient setConnectTimeout(int connectTimeout) {
        this.connectTimeout = connectTimeout;
        return this;
    }

    public HttpClient setReadTimeout(int readTimeout) {
        this.readTimeout = readTimeout;
        return this;
    }

    public HttpClient setFollowRedirects(boolean followRedirects) {
        this.followRedirects = followRedirects;
        return this;
    }

    public HttpClient setProxy(Proxy proxy) {
        this.proxy = proxy;
        return this;
    }

    public void destroy() {
        synchronized (this) {
            destroyed = true;
            if (client != null) {
                client.connectionPool().evictAll();
                client.dispatcher().executorService().shutdown();
            }
        }
    }

    @Override
    public void close() {
        destroy();
    }

    public HttpTextResult get(String url, Map<String, ?> params, RequestOptions options) throws IOException {
        options = ensureRequestOptions(options);
        Request request = getRequestBuilder(url, params, options.getHeaders()).build();
        return executeAndGetTextResult(request, options);
    }

    public HttpTextResult get(String url, Map<String, ?> params, Map<String, Object> headers) throws IOException {
        return get(url, params, headersAsOptions(headers));
    }

    public HttpTextResult get(String url, Map<String, ?> params) throws IOException {
        return get(url, params, (RequestOptions) null);
    }

    public HttpTextResult get(String url) throws IOException {
        return get(url, null, (RequestOptions) null);
    }

    public HttpTextResult post(String url, String mediaType, String body, RequestOptions options) throws IOException {
        options = ensureRequestOptions(options);
        Request.Builder builder = getRequestBuilder(url, null, options.getHeaders());

        RequestBody requestBody = body == null ? RequestBody.create(EMPTY, null)
                : RequestBody.create(body, MediaType.parse(mediaType));

        Request request = builder.post(requestBody).build();
        return executeAndGetTextResult(request, options);
    }

    public HttpTextResult post(String url, String mediaType, String body) throws IOException {
        return post(url, mediaType, body, (RequestOptions) null);
    }

    public HttpTextResult post(String url, String mediaType, String body, Map<String, Object> headers)
            throws IOException {
        return post(url, mediaType, body, headersAsOptions(headers));
    }

    public HttpTextResult postForm(String url, Map<String, ?> formData, RequestOptions options) throws IOException {
        options = ensureRequestOptions(options);
        Request.Builder builder = getRequestBuilder(url, null, options.getHeaders());

        FormBody.Builder bodyBuilder = new FormBody.Builder();
        if (formData != null && !formData.isEmpty()) {
            for (Entry<String, ?> entry : formData.entrySet()) {
                bodyBuilder.add(entry.getKey(), Str.parse(entry.getValue(), Str.EMPTY));
            }
        }

        Request request = builder.post(bodyBuilder.build()).build();
        return executeAndGetTextResult(request, options);
    }

    public HttpTextResult postForm(String url, Map<String, ?> formData, Map<String, Object> headers)
            throws IOException {
        return postForm(url, formData, headersAsOptions(headers));
    }

    public HttpTextResult postForm(String url, Map<String, ?> formData) throws IOException {
        return postForm(url, formData, (RequestOptions) null);
    }

    public HttpTextResult postJSON(String url, String body, RequestOptions options) throws IOException {
        return post(url, CONTENT_TYPE_JSON, body, options);
    }

    public HttpTextResult postJSON(String url, String body, Map<String, Object> headers) throws IOException {
        return post(url, CONTENT_TYPE_JSON, body, headers);
    }

    public HttpTextResult postJSON(String url, String body) throws IOException {
        return post(url, CONTENT_TYPE_JSON, body, (RequestOptions) null);
    }

    public HttpTextResult postMultipart(String url, Map<String, ?> body, RequestOptions options) throws IOException {
        options = ensureRequestOptions(options);
        Request.Builder builder = getRequestBuilder(url, null, options.getHeaders());

        MultipartBody.Builder bodyBuilder = new MultipartBody.Builder().setType(MultipartBody.FORM);
        for (Entry<String, ?> entry : body.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                value = Str.EMPTY;
            }
            switch (value) {
            case File file -> {
                RequestBody data = RequestBody.create(file, MediaType.parse(CONTENT_TYPE_STREAM));
                bodyBuilder.addFormDataPart(key, file.getName(), data);
            }
            case HttpUploadFile upload -> {
                String fileName = upload.getFileName() != null ? upload.getFileName() : upload.getFile().getName();
                String contentType = upload.getContentType() != null ? upload.getContentType() : CONTENT_TYPE_STREAM;
                RequestBody data = RequestBody.create(upload.getFile(), MediaType.parse(contentType));
                bodyBuilder.addFormDataPart(key, fileName, data);
            }
            default -> bodyBuilder.addFormDataPart(key, Str.parse(value));
            }
        }
        Request request = builder.post(bodyBuilder.build()).build();
        return executeAndGetTextResult(request, options);
    }

    public HttpTextResult postMultipart(String url, Map<String, ?> body, Map<String, Object> headers)
            throws IOException {
        return postMultipart(url, body, headersAsOptions(headers));
    }

    public HttpTextResult postMultipart(String url, Map<String, ?> body) throws IOException {
        return postMultipart(url, body, (RequestOptions) null);
    }

    public boolean download(String url, OutputStream out) throws IOException {
        return download(url, out, null);
    }

    public boolean download(String url, OutputStream out, HttpDownloadOptions options) throws IOException {
        if (options == null) {
            options = DEFAULT_DOWNLOAD_OPTIONS;
        }
        Request request = getRequestBuilder(url, options.getParams(), options.getHeaders()).build();
        try (OutputStream output = out; Response response = execute(request)) {
            if (options.getMaxSize() > 0) {
                long length = Num.parseLongValue(response.header("Content-Length"), -1);
                if (length > options.getMaxSize()) {
                    return false;
                }
            }
            if (options.isRetrieveResponseHeaders()) {
                Map<String, List<String>> headers = response.headers().toMultimap();
                Map<String, String> responseHeaders = new HashMap<>();
                for (Entry<String, List<String>> entry : headers.entrySet()) {
                    responseHeaders.put(entry.getKey(), entry.getValue().get(0));
                }
                options.setResponseHeaders(responseHeaders);
            }
            if (!response.isSuccessful()) {
                throw new IOException("Failed to download: " + url);
            }
            try (InputStream input = response.body().byteStream()) {
                return copyDownload(input, output, options.getMaxSize());
            }
        }
    }

    public long getContentLength(String url, Map<String, ?> params, Map<String, ?> headers) throws IOException {
        Request request = getRequestBuilder(url, params, headers).head().build();
        try (Response response = execute(request)) {
            return response.body().contentLength();
        }
    }

    public int idleConnectionCount() {
        return connectionPool.get().idleConnectionCount();
    }

    public int connectionCount() {
        return connectionPool.get().connectionCount();
    }

    public int getConnectTimeout() {
        return connectTimeout;
    }

    public int getReadTimeout() {
        return readTimeout;
    }

    public boolean isFollowRedirects() {
        return followRedirects;
    }

    public ConnectionPoolHolder getConnectionPool() {
        return connectionPool;
    }

    public Proxy getProxy() {
        return proxy;
    }

    public Authenticator getProxyAuthenticator() {
        return proxyAuthenticator;
    }

    public void setProxyAuthenticator(Authenticator proxyAuthenticator) {
        this.proxyAuthenticator = proxyAuthenticator;
    }

    private static boolean copyDownload(InputStream input, OutputStream output, long maxSize) throws IOException {
        byte[] buffer = new byte[8192];
        long transferred = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (maxSize > 0 && count > maxSize - transferred) {
                return false;
            }
            output.write(buffer, 0, count);
            transferred += count;
        }
        return true;
    }

    private OkHttpClient createClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder().connectTimeout(connectTimeout, TimeUnit.SECONDS)
                .readTimeout(readTimeout, TimeUnit.SECONDS);
        if (proxy != null) {
            builder.proxy(proxy);
        }
        if (proxyAuthenticator != null) {
            builder.proxyAuthenticator(proxyAuthenticator);
        }
        builder.connectionPool(connectionPool.get());
        builder.followRedirects(followRedirects);
        return builder.build();
    }

    private RequestOptions headersAsOptions(Map<String, Object> headers) {
        return headers == null ? null : new RequestOptions().setHeaders(headers);
    }

    private RequestOptions ensureRequestOptions(RequestOptions options) {
        return options == null ? DEFAULT_REQUEST_OPTIONS : options;
    }

    private String makeUrl(String url, Map<String, ?> params) {
        if (params == null || params.isEmpty()) {
            return url;
        }
        HttpUrl.Builder builder = HttpUrl.get(url).newBuilder();
        for (Entry<String, ?> entry : params.entrySet()) {
            builder.addQueryParameter(entry.getKey(), Str.parse(entry.getValue(), Str.EMPTY));
        }
        return builder.build().toString();
    }

    private Request.Builder getRequestBuilder(String url, Map<String, ?> params, Map<String, ?> headers) {
        Request.Builder builder = new Request.Builder().url(makeUrl(url, params));
        if (headers != null && !headers.isEmpty()) {
            for (Entry<String, ?> entry : headers.entrySet()) {
                builder.addHeader(entry.getKey(), Str.parse(entry.getValue(), Str.EMPTY));
            }
        }
        return builder;
    }

    private Response execute(Request request) throws IOException {
        if (destroyed) {
            throw new IOException("HttpClient already destroyed");
        }
        return getClient().newCall(request).execute();
    }

    private HttpTextResult executeAndGetTextResult(Request request, RequestOptions options) throws IOException {
        try (Response response = execute(request)) {
            return new HttpTextResult(response.code(), response.body().string(), response.headers(),
                    options.isRetainPriorResponseHeaders() && response.priorResponse() != null
                            ? response.priorResponse().headers()
                            : null);
        }
    }

    private synchronized OkHttpClient getClient() {
        if (client == null) {
            client = createClient();
        }
        return client;
    }
}
