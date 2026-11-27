package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import com.sunnysuperman.mountain.repository.annotation.Column;
import com.sunnysuperman.mountain.repository.annotation.Entity;
import com.sunnysuperman.mountain.repository.annotation.Id;
import com.sunnysuperman.mountain.repository.annotation.IdStrategy;
import com.sunnysuperman.mountain.repository.annotation.Table;
import com.sunnysuperman.mountain.repository.annotation.VersionControl;

class DBCRUDRepositoryColumnsTest {
    @Test
    void excludesDatabaseColumnNamesFromMappedColumns() {
        TestRepository repository = new TestRepository();

        assertEquals(Set.of("id", "display_name", "revision", "hidden_value"),
                splitColumns(repository.getColumnsExcluding(null)));
        assertEquals(Set.of("id", "display_name", "revision", "hidden_value"),
                splitColumns(repository.getColumnsExcluding(Set.of())));
        assertEquals(Set.of("id", "revision"),
                splitColumns(repository.getColumnsExcluding(Set.of("display_name", "hidden_value", "unknown"))));
        assertEquals(Set.of("display_name", "hidden_value"),
                splitColumns(repository.getColumnsExcluding(Set.of("id", "revision"))));
        assertEquals("select " + repository.getColumnsExcluding(Set.of("hidden_value")) + " from test_rows",
                new SqlBuilder("select ").append(repository.getColumnsExcluding(Set.of("hidden_value")))
                        .append(" from ").append(repository.getTable()).sql());
    }

    @Test
    void supportsEntitiesWithoutAnIdColumn() {
        assertEquals("value", new NoIdRepository().getColumnsExcluding(null));
    }

    private static Set<String> splitColumns(String columns) {
        return Arrays.stream(columns.split(",")).collect(Collectors.toSet());
    }

    @Entity
    @Table(name = "test_rows")
    public static class TestRow {
        @Id(strategy = IdStrategy.PROVIDED)
        @Column
        private Long id;

        @Column(name = "displayName")
        private String name;

        @Column
        @VersionControl
        private Long revision;

        @Column(updatable = false)
        private String hiddenValue;

        public Long getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public Long getRevision() {
            return revision;
        }

        public String getHiddenValue() {
            return hiddenValue;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public void setName(String name) {
            this.name = name;
        }

        public void setRevision(Long revision) {
            this.revision = revision;
        }

        public void setHiddenValue(String hiddenValue) {
            this.hiddenValue = hiddenValue;
        }
    }

    @Entity
    @Table(name = "no_id_rows")
    public static class NoIdRow {
        @Column
        private String value;

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }
    }

    private static final class TestRepository extends DBCRUDRepository<TestRow, Long> {
        @Override
        protected JdbcTemplate getJdbcTemplate() {
            return null;
        }
    }

    private static final class NoIdRepository extends DBCRUDRepository<NoIdRow, Long> {
        @Override
        protected JdbcTemplate getJdbcTemplate() {
            return null;
        }
    }
}
