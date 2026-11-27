package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import com.sunnysuperman.mountain.lang.pagination.Page;

class DBRepositoryPagingTest {
    @Test
    void preservesTotalAndOffsetWhenRequestedPageIsBeyondTheEnd() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:paging;DB_CLOSE_DELAY=-1", "sa",
                "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table if not exists paging_rows (id integer primary key)");
        jdbc.update("delete from paging_rows");
        jdbc.update("insert into paging_rows (id) values (1), (2), (3)");
        DBRepository repository = new DBRepository() {
            @Override
            protected JdbcTemplate getJdbcTemplate() {
                return jdbc;
            }
        };

        Page<Integer> derived = repository.findForPage("select id from paging_rows order by id", new Object[0], 10, 2,
                row -> ((Number) row.get("ID")).intValue());
        Page<Integer> explicit = repository.findForPage("select id from paging_rows order by id",
                "select count(*) from paging_rows", new Object[0], 10, 2, row -> ((Number) row.get("ID")).intValue());

        assertPage(derived);
        assertPage(explicit);
    }

    private static void assertPage(Page<Integer> page) {
        assertTrue(page.getContent().isEmpty());
        assertEquals(3, page.getTotal());
        assertEquals(10, page.getOffset());
        assertEquals(2, page.getLimit());
    }
}
