package com.sunnysuperman.mountain.httpclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;

class HttpClientTest {
    @TempDir
    Path directory;

    @Test
    void uploadsFilesAndExplicitFileMetadataAsMultipartFields() throws IOException, InterruptedException {
        Path path = Files.writeString(directory.resolve("payload.txt"), "payload-data");
        HttpUploadFile named = new HttpUploadFile();
        named.setFile(path.toFile());
        named.setFileName("renamed.txt");
        named.setContentType("text/plain");
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("text", "hello");
        fields.put("empty", null);
        fields.put("file", path.toFile());
        fields.put("named", named);
        try (MockWebServer server = new MockWebServer(); HttpClient client = new HttpClient(1)) {
            server.start();
            server.enqueue(new MockResponse.Builder().body("ok").build());
            assertEquals("ok", client.postMultipart(server.url("/upload").toString(), fields).getBody());
            var request = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(request);
            String body = request.getBody().utf8();
            assertTrue(body.contains("filename=\"payload.txt\""));
            assertTrue(body.contains("filename=\"renamed.txt\""));
            assertTrue(body.contains("payload-data"));
            assertTrue(body.contains("name=\"empty\""));
            HttpUploadFile defaults = new HttpUploadFile();
            defaults.setFile(path.toFile());
            server.enqueue(new MockResponse.Builder().body("ok").build());
            assertEquals("ok",
                    client.postMultipart(server.url("/upload").toString(), Map.of("file", defaults)).getBody());
        }
    }

    @Test
    void encodesQueryNamesAndValuesBeforeTheFragment() throws IOException, InterruptedException {
        try (MockWebServer server = new MockWebServer(); HttpClient client = new HttpClient(1)) {
            server.start();
            server.enqueue(new MockResponse.Builder().body("response").addHeader("X-Result", "ok").build());
            HttpTextResult result = client.get(server.url("/search?existing=1#section").toString(),
                    Map.of("a&b", "hello world#value"));
            assertEquals("response", result.getBody());
            assertEquals("ok", result.getHeader("X-Result"));
            var request = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(request);
            var url = request.getUrl();
            assertNotNull(url);
            assertEquals("hello world#value", url.queryParameter("a&b"));
            assertEquals("1", url.queryParameter("existing"));
        }
    }

    @Test
    void boundsChunkedDownloadsWithoutAContentLength() throws IOException {
        try (MockWebServer server = new MockWebServer(); HttpClient client = new HttpClient(1)) {
            server.start();
            server.enqueue(new MockResponse.Builder().chunkedBody("small", 2).build());
            ByteArrayOutputStream accepted = new ByteArrayOutputStream();
            assertTrue(client.download(server.url("/accepted").toString(), accepted,
                    new HttpDownloadOptions().setMaxSize(5)));
            assertEquals("small", accepted.toString(StandardCharsets.UTF_8));

            server.enqueue(new MockResponse.Builder().chunkedBody("too large", 2).build());
            ByteArrayOutputStream rejected = new ByteArrayOutputStream();
            assertFalse(client.download(server.url("/rejected").toString(), rejected,
                    new HttpDownloadOptions().setMaxSize(5)));
            assertTrue(rejected.size() <= 5);
        }
    }

    @Test
    void rejectsAnOversizedDeclaredBodyAndHttpErrors() throws IOException {
        try (MockWebServer server = new MockWebServer(); HttpClient client = new HttpClient(1)) {
            server.start();
            server.enqueue(new MockResponse.Builder().body("too large").build());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            assertFalse(
                    client.download(server.url("/large").toString(), output, new HttpDownloadOptions().setMaxSize(1)));
            assertEquals(0, output.size());
            server.enqueue(new MockResponse.Builder().code(404).build());
            assertThrows(IOException.class,
                    () -> client.download(server.url("/missing").toString(), new ByteArrayOutputStream()));
        }
    }

    @Test
    void exposesResponseHeadersOnSuccessfulDownloads() throws IOException {
        try (MockWebServer server = new MockWebServer(); HttpClient client = new HttpClient(1)) {
            server.start();
            server.enqueue(new MockResponse.Builder().body("data").addHeader("X-Result", "ok").build());
            HttpDownloadOptions options = new HttpDownloadOptions().setRetrieveResponseHeaders(true);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            assertTrue(client.download(server.url("/file").toString(), output, options));
            assertEquals("data", output.toString(StandardCharsets.UTF_8));
            assertTrue(options.getResponseHeaders().entrySet().stream()
                    .anyMatch(entry -> entry.getKey().equalsIgnoreCase("X-Result") && entry.getValue().equals("ok")));
        }
    }
}
