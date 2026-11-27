package com.sunnysuperman.mountain.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;

class ApiMockTest {
    @TempDir
    Path directory;

    @Test
    void sendsGetFormJsonAndFileRequestsUsingScopedClients() throws IOException, InterruptedException {
        Path file = Files.writeString(directory.resolve("upload.txt"), "uploaded");
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            for (int index = 0; index < 5; index++) {
                server.enqueue(new MockResponse.Builder().body("ok").build());
            }
            BuiltinApiMock api = new LocalApi(server);
            api.get("/resource", "id", 1);
            assertEquals("ok", api.getResponseBody());
            var get = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(get);
            assertEquals("GET", get.getMethod());
            api.post("/resource", Map.of("name", "mountain"));
            var form = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(form);
            assertEquals("name=mountain", form.getBody().utf8());
            api.postJSON("/resource", Map.of("name", "mountain"));
            var json = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(json);
            assertEquals("{\"name\":\"mountain\"}", json.getBody().utf8());
            api.postJSON("/resource", "{\"literal\":true}");
            var literal = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(literal);
            assertEquals("{\"literal\":true}", literal.getBody().utf8());
            api.post("/upload", Map.of("file", file.toFile()));
            var upload = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(upload);
            assertTrue(upload.getBody().utf8().contains("uploaded"));
        }
    }

    @Test
    void downloadsIntoAnAtomicallyCreatedTemporaryFile() throws IOException {
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            server.enqueue(new MockResponse.Builder().body("downloaded").build());
            Tester tester = new LocalTester();
            Path downloaded = tester.downloadFile(server.url("/file").toString()).toPath();
            try {
                assertEquals("downloaded", Files.readString(downloaded));
                assertTrue(Files.isRegularFile(downloaded));
            } finally {
                Files.delete(downloaded);
            }
        }
    }

    private static final class LocalApi extends BuiltinApiMock {
        private final MockWebServer server;

        private LocalApi(MockWebServer server) {
            this.server = server;
        }

        @Override
        protected String wrapUrl(String path) {
            return server.url(path).toString();
        }
    }

    private static final class LocalTester extends Tester {
    }
}
