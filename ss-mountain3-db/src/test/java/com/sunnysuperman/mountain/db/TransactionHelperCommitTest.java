package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import com.sunnysuperman.mountain.transaction.TransactionAwareWork;
import com.sunnysuperman.mountain.transaction.TransactionHelper;

class TransactionHelperCommitTest {
    @Test
    void postCommitWorkCanObserveCommittedData() {
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        JdbcTemplate observer = new JdbcTemplate(new DriverManagerDataSource(url));
        jdbc.execute("create table events(id int primary key)");
        TransactionTemplate template = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        TransactionHelper helper = new TransactionHelper(template);
        AtomicInteger observedRows = new AtomicInteger();

        helper.doTransaction(new TransactionAwareWork() {
            @Override
            public void doTransaction() {
                jdbc.update("insert into events(id) values (1)");
            }

            @Override
            public void afterTransaction() {
                observedRows.set(observer.queryForObject("select count(*) from events", Integer.class));
            }
        });

        assertEquals(1, observedRows.get());
    }
}
