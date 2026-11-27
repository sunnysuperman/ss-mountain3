package com.sunnysuperman.mountain.es8;

public interface IndexDocument {
    /** 文档 ID。返回 null 时由 Elasticsearch 生成。 */
    String documentId();
}
