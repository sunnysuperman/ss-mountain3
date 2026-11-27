package com.sunnysuperman.mountain.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.PreparedStatementCallback;

import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.repository.RepositoryException;

public class InsertPreparedStatementCallback<T> implements PreparedStatementCallback<T> {
    private Object[] params;
    private Class<T> generatedKeyClass;

    public InsertPreparedStatementCallback(Object[] params, Class<T> generatedKeyClass) {
        super();
        this.params = params;
        this.generatedKeyClass = generatedKeyClass;
    }

    @Override
    public T doInPreparedStatement(PreparedStatement ps) throws SQLException, DataAccessException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
        ps.executeUpdate();

        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (rs.next()) {
                return convertGeneratedKey(rs.getObject(1), generatedKeyClass);
            }
            throw new RepositoryException("Insert did not return a generated key");
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T convertGeneratedKey(Object k, Class<T> generatedKeyClass) {
        if (k == null) {
            throw new RepositoryException("Generated key must not be null");
        }
        Number convertedKey;
        if (generatedKeyClass == Long.class) {
            convertedKey = Num.parseLong(k);
        } else if (generatedKeyClass == Integer.class) {
            convertedKey = Num.parseInteger(k);
        } else if (generatedKeyClass == Number.class) {
            convertedKey = Num.parseNumber(k);
        } else {
            throw new RepositoryException("Unknown generated key class: " + generatedKeyClass);
        }
        return (T) convertedKey;
    }
}
