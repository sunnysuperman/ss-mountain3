package com.sunnysuperman.mountain.es8;

import java.net.URI;
import java.util.List;

import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;

import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonInclude.Value;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.lang.utils.Str;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;

@AutoConfiguration
public class SearchAutoConfiguration {
    @Bean
    @ConfigurationProperties("ss-mountain.search")
    public SearchProperties searchProperties() {
        return new SearchProperties();
    }

    @Bean
    @ConditionalOnMissingBean(ElasticsearchClient.class)
    public ElasticsearchClient elasticsearchClient(SearchProperties properties) {
        SearchProperties.EsProperties es = properties.getEs();
        List<URI> uris = es.getUris().stream().map(SearchAutoConfiguration::parseUri).toList();
        HttpHost[] hosts = uris.stream().map(uri -> new HttpHost(uri.getHost(), uri.getPort(), uri.getScheme()))
                .toArray(HttpHost[]::new);
        RestClientBuilder builder = RestClient.builder(hosts);
        BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        if (Str.isNotEmpty(es.getUsername())) {
            credentials.setCredentials(AuthScope.ANY,
                    new UsernamePasswordCredentials(es.getUsername(), es.getPassword()));
        }
        for (URI uri : uris) {
            String userInfo = uri.getUserInfo();
            if (Str.isNotEmpty(userInfo)) {
                String[] userAndPassword = userInfo.split(":", 2);
                credentials.setCredentials(new AuthScope(uri.getHost(), uri.getPort()), new UsernamePasswordCredentials(
                        userAndPassword[0], userAndPassword.length == 2 ? userAndPassword[1] : null));
            }
        }
        builder.setHttpClientConfigCallback(client -> client.setDefaultCredentialsProvider(credentials));
        JsonMapper mapper = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .defaultPropertyInclusion(Value.construct(Include.NON_NULL, Include.NON_NULL)).build();
        return new ElasticsearchClient(new RestClientTransport(builder.build(), new JacksonJsonpMapper(mapper)));
    }

    @Bean
    public SearchHelper searchHelper(ElasticsearchClient client, SearchProperties properties, EnvHelper envHelper) {
        return new SearchHelper(client, properties, envHelper);
    }

    private static URI parseUri(String value) {
        return URI.create(value.contains("://") ? value : "http://" + value);
    }
}
