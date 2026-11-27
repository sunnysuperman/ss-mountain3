package com.sunnysuperman.mountain.db;

import org.springframework.jdbc.core.JdbcTemplate;

import jakarta.annotation.Resource;

public abstract class PrimarySimpleDBRepository extends DBRepository {
    @Resource
    private JdbcTemplate jdbcTemplate;

    @Override
    protected JdbcTemplate getJdbcTemplate() {
        return jdbcTemplate;
    }
}
