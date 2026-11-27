package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import com.sunnysuperman.mountain.db.converter.BooleanConverter;
import com.sunnysuperman.mountain.db.converter.CodeAwareEnumConverter;
import com.sunnysuperman.mountain.db.converter.CodeAwareEnumListConverter;
import com.sunnysuperman.mountain.db.converter.EmptyStringConverter;
import com.sunnysuperman.mountain.db.converter.StringListConverter;
import com.sunnysuperman.mountain.db.converter.ZeroIntegerConverter;
import com.sunnysuperman.mountain.db.converter.ZeroLongConverter;
import com.sunnysuperman.mountain.lang.enums.CodeAwareEnum;
import com.sunnysuperman.mountain.repository.annotation.Column;
import com.sunnysuperman.mountain.repository.annotation.Entity;
import com.sunnysuperman.mountain.repository.annotation.Id;
import com.sunnysuperman.mountain.repository.annotation.IdStrategy;
import com.sunnysuperman.mountain.repository.annotation.Table;

class ConvertedEntityRepositoryTest {
    @Test
    void roundTripsAnnotatedConvertersThroughJdbc() throws SQLException {
        try (Database database = new Database()) {
            ConvertedRow row = new ConvertedRow();
            row.setId(1L);
            row.setEnabled(true);
            row.setQuantity(7);
            row.setTotal(5_000_000_000L);
            row.setLabel("中文值");
            row.setTags(List.of("alpha", "beta"));
            row.setStatus(Status.ACTIVE);
            row.setStatuses(List.of(Status.DISABLED, Status.ACTIVE));
            database.repository.insert(row);

            assertEquals(1, database.jdbc.queryForObject("select enabled from converted_rows", Integer.class));
            assertEquals("alpha,beta", database.jdbc.queryForObject("select tags from converted_rows", String.class));
            assertEquals("[2,1]", database.jdbc.queryForObject("select statuses from converted_rows", String.class));
            ConvertedRow loaded = database.repository.findById(1L);
            assertNotNull(loaded);
            assertTrue(loaded.getEnabled());
            assertEquals(row.getQuantity(), loaded.getQuantity());
            assertEquals(row.getTotal(), loaded.getTotal());
            assertEquals(row.getLabel(), loaded.getLabel());
            assertEquals(row.getTags(), loaded.getTags());
            assertEquals(row.getStatus(), loaded.getStatus());
            assertEquals(row.getStatuses(), loaded.getStatuses());

            row.setEnabled(false);
            database.repository.save(row);
            assertFalse(database.repository.findById(1L).getEnabled());
        }
    }

    @Test
    void preservesNullAndSentinelColumnSemantics() throws SQLException {
        try (Database database = new Database()) {
            ConvertedRow row = new ConvertedRow();
            row.setId(2L);
            database.repository.insert(row);
            assertEquals(0, database.jdbc.queryForObject("select quantity from converted_rows", Integer.class));
            assertEquals(0L, database.jdbc.queryForObject("select total from converted_rows", Long.class));
            assertEquals("", database.jdbc.queryForObject("select label from converted_rows", String.class));
            assertNullFields(database.repository.findById(2L));

            database.jdbc.update("update converted_rows set quantity=null,total=null,label=null");
            assertNullFields(database.repository.findById(2L));
        }
    }

    @Test
    void mapsUnknownEnumCodesToNullWithoutChangingKnownCodes() throws SQLException {
        try (Database database = new Database()) {
            database.jdbc.update("insert into converted_rows(id,status,statuses) values(?,?,?)", 3L, 99, "[2,1]");
            ConvertedRow loaded = database.repository.findById(3L);
            assertNotNull(loaded);
            assertNull(loaded.getStatus());
            assertEquals(List.of(Status.DISABLED, Status.ACTIVE), loaded.getStatuses());
        }
    }

    private static void assertNullFields(ConvertedRow row) {
        assertNotNull(row);
        assertNull(row.getEnabled());
        assertNull(row.getQuantity());
        assertNull(row.getTotal());
        assertNull(row.getLabel());
        assertNull(row.getTags());
        assertNull(row.getStatus());
        assertNull(row.getStatuses());
    }

    public enum Status implements CodeAwareEnum {
        ACTIVE((byte) 1), DISABLED((byte) 2);

        private final byte code;

        Status(byte code) {
            this.code = code;
        }

        @Override
        public byte code() {
            return code;
        }
    }

    public static class StatusListConverter extends CodeAwareEnumListConverter<Status> {
    }

    @Entity
    @Table(name = "converted_rows")
    public static class ConvertedRow {
        @Column
        @Id(strategy = IdStrategy.PROVIDED)
        private Long id;

        @Column(converter = BooleanConverter.class)
        private Boolean enabled;

        @Column(converter = ZeroIntegerConverter.class)
        private Integer quantity;

        @Column(converter = ZeroLongConverter.class)
        private Long total;

        @Column(converter = EmptyStringConverter.class)
        private String label;

        @Column(converter = StringListConverter.class)
        private List<String> tags;

        @Column(converter = CodeAwareEnumConverter.class)
        private Status status;

        @Column(converter = StatusListConverter.class)
        private List<Status> statuses;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Boolean getEnabled() {
            return enabled;
        }

        public void setEnabled(Boolean enabled) {
            this.enabled = enabled;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        public Long getTotal() {
            return total;
        }

        public void setTotal(Long total) {
            this.total = total;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }

        public Status getStatus() {
            return status;
        }

        public void setStatus(Status status) {
            this.status = status;
        }

        public List<Status> getStatuses() {
            return statuses;
        }

        public void setStatuses(List<Status> statuses) {
            this.statuses = statuses;
        }
    }

    private static final class Database implements AutoCloseable {
        private final Connection connection;
        private final JdbcTemplate jdbc;
        private final DBCRUDRepository<ConvertedRow, Long> repository;

        private Database() throws SQLException {
            connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";DATABASE_TO_LOWER=TRUE");
            jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            repository = new DBCRUDRepository<ConvertedRow, Long>() {
                @Override
                protected JdbcTemplate getJdbcTemplate() {
                    return jdbc;
                }
            };
            jdbc.execute("create table converted_rows(id bigint primary key,enabled int,quantity int,total bigint,"
                    + "label varchar(100),tags varchar(100),status int,statuses varchar(100))");
        }

        @Override
        public void close() throws SQLException {
            connection.close();
        }
    }
}
