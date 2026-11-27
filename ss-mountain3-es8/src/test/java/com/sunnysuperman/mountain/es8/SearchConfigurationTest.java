package com.sunnysuperman.mountain.es8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sunnysuperman.mountain.lang.utils.Jsons;

import co.elastic.clients.elasticsearch.core.SearchRequest;

class SearchConfigurationTest {
    private static final String INDEX = "/mountain-search-fixture";
    private static final String JSON_TYPE = "application/vnd.elasticsearch+json; compatible-with=8";
    private static final String SHARDS = """
            "_shards":{"total":1,"successful":1,"skipped":0,"failed":0}
            """;
    private static final String SEARCH_RESPONSE = """
            {"took":1,"timed_out":false,%s,
            "hits":{"total":{"value":7,"relation":"eq"},"max_score":1,
            "hits":[{"_index":"mountain-search-fixture","_id":"42","_score":1,
            "_source":{"id":42,"title":"Mountain","_class":"legacy.SearchDocument"}}]}}
            """.formatted(SHARDS);
    private static final String INDEX_RESPONSE = """
            {"_index":"mountain-search-fixture","_id":"42","_version":1,"result":"created",
            %s,"_seq_no":0,"_primary_term":1}
            """.formatted(SHARDS);
    private static final String MISSING_INDEX = """
            {"error":{"type":"index_not_found_exception","reason":"no such index"},"status":404}
            """;

    @Test
    void usesEs8ProtocolForProductWritesAndSearches() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ConcurrentLinkedQueue<CapturedRequest> requests = new ConcurrentLinkedQueue<>();
        server.createContext("/", exchange -> respond(exchange, requests));
        server.start();
        try {
            SpringApplication application = new SpringApplication(Fixture.class);
            application.setWebApplicationType(WebApplicationType.NONE);
            String uri = "http://127.0.0.1:" + server.getAddress().getPort();
            application.setDefaultProperties(Map.of("spring.main.banner-mode", "off", "spring.application.name",
                    "mountain-search", "spring.config.import", "classpath:search-test.yml", "search-test.uri", uri));
            try (var context = application.run()) {
                SearchHelper helper = context.getBean(SearchHelper.class);
                assertEquals(uri, context.getBean(SearchProperties.class).getEs().getUris().getFirst());

                SearchDocument document = new SearchDocument(42, "Mountain");
                helper.save(document);
                assertEquals(7, helper.countAll(SearchDocument.class));
                var page = helper.searchForPage(
                        new SearchRequest.Builder().query(helper.wrapTextQuery("title", "Mountain")), 3, 2,
                        SearchDocument.class, items -> items);
                assertEquals(List.of(document), page.getContent());
                assertEquals(7, page.getTotal());
                assertEquals(3, page.getOffset());

                var pullPage = helper.searchForPullPage(new SearchRequest.Builder(), "6", 1, SearchDocument.class,
                        items -> items);
                assertEquals(List.of(document), pullPage.getContent());
                assertFalse(pullPage.isHasMore());

                var emptyPage = helper.searchForPage(new SearchRequest.Builder(), 3, 2, MissingDocument.class,
                        items -> items);
                assertEquals(0, emptyPage.getTotal());
                assertEquals(3, emptyPage.getOffset());
                assertTrue(emptyPage.getContent().isEmpty());
                helper.delete("42", MissingDocument.class);
                helper.saveMany(List.of(document, new SearchDocument(43, "Second")));
                helper.deleteAll(SearchDocument.class);
            }
        } finally {
            server.stop(0);
        }

        List<CapturedRequest> recorded = List.copyOf(requests);
        assertEquals(List.of(INDEX + "/_doc/42", INDEX + "/_count", INDEX + "/_search", INDEX + "/_search",
                "/mountain-search-missing/_search", "/mountain-search-missing/_doc/42", "/_bulk",
                INDEX + "/_delete_by_query"), recorded.stream().map(CapturedRequest::path).toList());
        String credentials = Base64.getEncoder()
                .encodeToString("reader:test-password".getBytes(StandardCharsets.UTF_8));
        for (CapturedRequest request : recorded) {
            assertEquals("Basic " + credentials, request.authorization());
            assertTrue(request.accept().contains("compatible-with=8"));
        }
        assertEquals("PUT", recorded.getFirst().method());
        assertTrue(recorded.getFirst().contentType().contains("compatible-with=8"));
        var document = Jsons.getReadMapper().readTree(recorded.getFirst().body());
        assertEquals(42, document.path("id").asInt());
        assertEquals("Mountain", document.path("title").asString());
        assertFalse(document.has("documentId"));

        var search = Jsons.getReadMapper().readTree(recorded.get(2).body());
        assertTrue(recorded.get(2).contentType().contains("compatible-with=8"));
        assertEquals(3, search.path("from").asInt());
        assertEquals(2, search.path("size").asInt());
        assertEquals("Mountain", search.at("/query/match_phrase/title/query").asString());

        List<String> bulk = recorded.get(6).body().lines().toList();
        assertEquals(4, bulk.size());
        assertEquals(INDEX.substring(1),
                Jsons.getReadMapper().readTree(bulk.getFirst()).at("/index/_index").asString());
        assertEquals("Second", Jsons.getReadMapper().readTree(bulk.getLast()).path("title").asString());
    }

    private static void respond(HttpExchange exchange, ConcurrentLinkedQueue<CapturedRequest> requests)
            throws IOException {
        try (exchange) {
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (authorization == null) {
                exchange.getResponseHeaders().set("WWW-Authenticate", "Basic realm=\"search-test\"");
                exchange.sendResponseHeaders(401, -1);
                return;
            }
            String path = exchange.getRequestURI().getPath();
            requests.add(new CapturedRequest(exchange.getRequestMethod(), path, authorization,
                    exchange.getRequestHeaders().getFirst("Accept"),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            String response = switch (path) {
            case INDEX + "/_doc/42" -> INDEX_RESPONSE;
            case INDEX + "/_count" -> "{\"count\":7," + SHARDS + "}";
            case INDEX + "/_search" -> SEARCH_RESPONSE;
            case "/_bulk" -> "{\"took\":1,\"errors\":false,\"items\":[]}";
            case INDEX + "/_delete_by_query" -> "{\"timed_out\":false,\"deleted\":2,\"failures\":[]}";
            default -> MISSING_INDEX;
            };
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", JSON_TYPE);
            exchange.getResponseHeaders().set("X-Elastic-Product", "Elasticsearch");
            exchange.sendResponseHeaders(response.equals(MISSING_INDEX) ? 404 : 200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Fixture {
    }

    @SearchIndex("fixture")
    record SearchDocument(long id, String title) implements IndexDocument {
        @Override
        public String documentId() {
            return Long.toString(id);
        }
    }

    @SearchIndex("missing")
    record MissingDocument(long id) {
    }

    private record CapturedRequest(String method, String path, String authorization, String accept, String contentType,
            String body) {
    }
}
