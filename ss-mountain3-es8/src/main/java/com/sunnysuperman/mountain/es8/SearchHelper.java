package com.sunnysuperman.mountain.es8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.exception.Exceptions;
import com.sunnysuperman.mountain.lang.pagination.MarkerUtils;
import com.sunnysuperman.mountain.lang.pagination.Page;
import com.sunnysuperman.mountain.lang.pagination.PullPage;
import com.sunnysuperman.mountain.lang.pagination.PullPageRequest;
import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.ErrorCause;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.CountResponse;
import co.elastic.clients.elasticsearch.core.DeleteByQueryResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.core.search.TotalHits;

public class SearchHelper {
    private static final Logger LOG = LoggerFactory.getLogger(SearchHelper.class);

    private final ElasticsearchClient client;

    private final String indexPrefix;

    public SearchHelper(ElasticsearchClient client, SearchProperties searchProperties, EnvHelper envHelper) {
        this.client = client;
        indexPrefix = makeIndexPrefix(searchProperties, envHelper);
        LOG.info(">>>[ss-mountain-es8] Initialized with index prefix '{}'", indexPrefix);
    }

    public void save(IndexDocument document) {
        String indexName = getIndexName(document.getClass());
        execute(() -> client.index(i -> i.index(indexName).id(document.documentId()).document(document)));
    }

    public void saveMany(List<? extends IndexDocument> documents) {
        if (documents.isEmpty()) {
            return;
        }
        if (documents.size() == 1) {
            save(documents.getFirst());
            return;
        }

        BulkRequest.Builder bulk = new BulkRequest.Builder();
        for (IndexDocument document : documents) {
            String indexName = getIndexName(document.getClass());
            bulk.operations(op -> op.index(i -> i.index(indexName).id(document.documentId()).document(document)));
        }

        BulkResponse response = execute(() -> client.bulk(bulk.build()));
        if (response.errors()) {
            String reason = response.items().stream().map(BulkResponseItem::error).filter(Objects::nonNull)
                    .map(ErrorCause::reason).filter(Objects::nonNull).findFirst().orElse("unknown error");
            throw Exceptions.wrapRuntimeException("Elasticsearch bulk indexing failed: " + reason);
        }
    }

    public void delete(String id, Class<?> clazz) {
        String indexName = getIndexName(clazz);
        executeIfIndexExists(() -> client.delete(d -> d.index(indexName).id(id)));
    }

    public <T> void deleteAll(Class<T> clazz) {
        String indexName = getIndexName(clazz);
        DeleteByQueryResponse response = executeIfIndexExists(
                () -> client.deleteByQuery(d -> d.index(indexName).query(q -> q.matchAll(m -> m))));
        if (response != null && (Boolean.TRUE.equals(response.timedOut()) || !response.failures().isEmpty())) {
            throw Exceptions.wrapRuntimeException("Elasticsearch delete by query did not complete for " + indexName);
        }
    }

    public long countAll(Class<?> clazz) {
        return count(null, clazz);
    }

    public long count(Query query, Class<?> clazz) {
        String indexName = getIndexName(clazz);
        CountResponse response = executeIfIndexExists(() -> client.count(c -> c.index(indexName).query(query)));
        return response == null ? 0 : response.count();
    }

    public <T, R> List<R> searchForList(SearchRequest.Builder queryBuilder, int limit, Class<T> clazz,
            ResultWrapper<T, R> wrapper) {
        return wrapHits(search(queryBuilder, 0, limit, clazz), wrapper);
    }

    public <T, R> PullPage<R> searchForPullPage(SearchRequest.Builder queryBuilder, PullPageRequest pullPageReq,
            Class<T> clazz, ResultWrapper<T, R> wrapper) {
        return searchForPullPage(queryBuilder, pullPageReq.getMarker(), pullPageReq.getLimit(), clazz, wrapper);
    }

    public <T, R> PullPage<R> searchForPullPage(SearchRequest.Builder queryBuilder, String marker, int limit,
            Class<T> clazz, ResultWrapper<T, R> wrapper) {
        int offset = MarkerUtils.parseOffset(marker);
        queryBuilder.trackTotalHits(t -> t.enabled(true));
        SearchResponse<T> response = search(queryBuilder, offset, limit, clazz);
        List<R> content = wrapHits(response, wrapper);
        if (response == null || response.hits().hits().isEmpty()) {
            return PullPage.empty();
        }
        long nextOffset = (long) offset + response.hits().hits().size();
        return PullPage.of(content, Long.toString(nextOffset), nextOffset < countHits(response));
    }

    public <T, R> Page<R> searchForPage(SearchRequest.Builder queryBuilder, int offset, int limit, Class<T> clazz,
            ResultWrapper<T, R> wrapper) {
        queryBuilder.trackTotalHits(t -> t.enabled(true));
        SearchResponse<T> response = search(queryBuilder, offset, limit, clazz);
        return Page.of(wrapHits(response, wrapper), Num.long2int(countHits(response)), offset, limit);
    }

    public Query wrapTextQuery(String key, String text) {
        if (Str.isEmpty(text)) {
            throw new IllegalArgumentException("Require text");
        }
        return Query.of(q -> q.matchPhrase(mp -> mp.field(key).query(text)));
    }

    private <T> SearchResponse<T> search(SearchRequest.Builder queryBuilder, int offset, int limit, Class<T> clazz) {
        if (offset < 0 || limit <= 0) {
            throw new IllegalArgumentException("Search requires a non-negative offset and a positive limit");
        }
        String indexName = getIndexName(clazz);
        SearchRequest request = queryBuilder.index(indexName).from(offset).size(limit).build();
        if (!request.index().equals(List.of(indexName))) {
            throw new IllegalArgumentException("SearchHelper resolves the index from the document type");
        }
        return executeIfIndexExists(() -> client.search(request, clazz));
    }

    private static <T, R> List<R> wrapHits(SearchResponse<T> response, ResultWrapper<T, R> wrapper) {
        if (response == null || response.hits().hits().isEmpty()) {
            return List.of();
        }
        List<T> hits = response.hits().hits().stream().map(Hit::source).toList();
        try {
            return wrapper.wrap(hits);
        } catch (Exception e) {
            throw Exceptions.wrapRuntimeException(e);
        }
    }

    private static long countHits(SearchResponse<?> response) {
        if (response == null) {
            return 0;
        }
        TotalHits total = response.hits().total();
        return total == null ? response.hits().hits().size() : total.value();
    }

    private static <T> T executeIfIndexExists(SearchOperation<T> operation) {
        try {
            return execute(operation);
        } catch (ElasticsearchException e) {
            if ("index_not_found_exception".equals(e.error().type())) {
                return null;
            }
            throw e;
        }
    }

    private static <T> T execute(SearchOperation<T> operation) {
        try {
            return operation.run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String makeIndexPrefix(SearchProperties searchProperties, EnvHelper envHelper) {
        StringBuilder prefix = new StringBuilder();
        if (searchProperties.isUseProfileAsNamespace()) {
            prefix.append(Str.or(searchProperties.getProfile(), envHelper.getProfile())).append('-');
        }
        if (searchProperties.isUseAppNameAsNamespace()) {
            prefix.append(Str.or(searchProperties.getAppName(), envHelper.getApplicationName())).append('-');
        }
        return prefix.toString();
    }

    private String getIndexName(Class<?> clazz) {
        SearchIndex index = clazz.getAnnotation(SearchIndex.class);
        if (index == null || Str.isEmpty(index.value())) {
            throw new IllegalArgumentException("Missing @SearchIndex on " + clazz.getName());
        }
        return indexPrefix + index.value();
    }

    @FunctionalInterface
    private interface SearchOperation<T> {
        T run() throws IOException;
    }
}
