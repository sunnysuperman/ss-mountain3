package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import com.sunnysuperman.mountain.repository.RepositoryException;

class DBRepositoryTest {
    @Test
    void retrievesGeneratedKeysForSingleRowsAndBatches() throws SQLException {
        try (Database database = new Database()) {
            Long key = database.repository.insertDoc("widgets", Map.of("name", "O'Reilly", "quantity", 1), Long.class);
            assertNotNull(key);
            assertEquals("O'Reilly",
                    database.jdbc.queryForObject("select name from widgets where id=?", String.class, key));
            List<Map<String, Object>> rows = List.of(Map.of("name", "one", "quantity", 1),
                    Map.of("name", "two", "quantity", 2));
            List<Long> keys = database.repository.insertDocs("widgets", rows, Long.class);
            assertEquals(2, keys.size());
            assertTrue(keys.get(1) > keys.get(0));
            assertEquals(3, database.jdbc.queryForObject("select count(*) from widgets", Integer.class));
            assertTrue(database.repository.insertDocs("widgets", List.of(), Long.class).isEmpty());
        }
    }

    @Test
    void bindsIncrementFunctionAndFilterParametersInOrder() throws SQLException {
        try (Database database = new Database()) {
            Long id = database.repository.insertDoc("widgets", Map.of("name", "before", "quantity", 1), Long.class);
            Map<String, Object> changes = new LinkedHashMap<>();
            changes.put("$inc", Map.of("quantity", 2));
            changes.put("name", new DBFunction("upper(?)", List.of("changed")));
            changes.put("$unknown", false);
            assertEquals(1, database.repository.updateDoc("widgets", changes, "id", id));
            assertEquals(3, database.jdbc.queryForObject("select quantity from widgets where id=?", Integer.class, id));
            assertEquals("CHANGED",
                    database.jdbc.queryForObject("select name from widgets where id=?", String.class, id));
            assertEquals(1, database.repository.updateDoc("widgets", Map.of("quantity", 5), "id", id));
            assertEquals(5, database.jdbc.queryForObject("select quantity from widgets where id=?", Integer.class, id));
        }
    }

    @Test
    void insertsRowsWithoutRequestingGeneratedKeys() throws SQLException {
        try (Database database = new Database()) {
            assertTrue(database.repository.insertDoc("widgets", Map.of("name", "one", "quantity", 1)));
            List<Map<String, Object>> rows = List.of(Map.of("name", "two", "quantity", 2),
                    Map.of("name", "three", "quantity", 3));
            database.repository.insertDocs("widgets", rows);
            database.repository.insertDocs("widgets", List.of(Map.of("name", "four", "quantity", 4)));
            assertEquals(4, database.jdbc.queryForObject("select count(*) from widgets", Integer.class));
        }
    }

    @Test
    void rejectsMissingGeneratedKeys() throws SQLException {
        try (Database database = new Database()) {
            Map<String, Object> row = Map.of("name", "missing-key");
            List<Map<String, Object>> rows = List.of(row, row);
            assertThrows(RepositoryException.class, () -> database.repository.insertDoc("no_keys", row, Long.class));
            assertThrows(RepositoryException.class, () -> database.repository.insertDocs("no_keys", rows, Long.class));
            assertFalse(database.jdbc.queryForList("select * from no_keys").isEmpty());
        }
        assertThrows(RepositoryException.class,
                () -> InsertPreparedStatementCallback.convertGeneratedKey(null, Long.class));
    }

    private static final class Database implements AutoCloseable {
        private final Connection connection;
        private final JdbcTemplate jdbc;
        private final DBRepository repository;

        private Database() throws SQLException {
            connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
            jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            repository = new DBRepository() {
                @Override
                protected JdbcTemplate getJdbcTemplate() {
                    return jdbc;
                }
            };
            jdbc.execute(
                    "create table widgets(id bigint generated by default as identity primary key, name varchar(100), quantity int)");
            jdbc.execute("create table no_keys(name varchar(100))");
        }

        @Override
        public void close() throws SQLException {
            connection.close();
        }
    }
}
