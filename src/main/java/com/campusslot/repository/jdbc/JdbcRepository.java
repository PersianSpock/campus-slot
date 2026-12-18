package com.campusslot.repository.jdbc;

import com.campusslot.database.DatabaseManager;
import com.campusslot.exception.DataAccessException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Prepared-statement plumbing shared by the JDBC repositories. */
abstract class JdbcRepository {

    /** Fixed-width timestamps, so that text comparison in SQL matches time order. */
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /** Turns the current row of a result set into an object. */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    private final DatabaseManager database;

    protected JdbcRepository(DatabaseManager database) {
        this.database = database;
    }

    protected static String toText(LocalDateTime moment) {
        return moment.format(TIMESTAMP);
    }

    protected static LocalDateTime toDateTime(String text) {
        return LocalDateTime.parse(text, TIMESTAMP);
    }

    protected <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rows.next()) {
                    results.add(mapper.map(rows));
                }
                return results;
            }
        } catch (SQLException e) {
            throw new DataAccessException("A database query failed.", e);
        }
    }

    protected <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        return query(sql, mapper, params).stream().findFirst();
    }

    /** Runs an insert and returns the generated id. */
    protected long insert(String sql, Object... params) {
        try (PreparedStatement statement =
                     database.connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, params);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("A record could not be saved.", e);
        }
    }

    protected int execute(String sql, Object... params) {
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            bind(statement, params);
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("A record could not be updated.", e);
        }
    }

    protected <T> T inTransaction(Supplier<T> work) {
        return database.inTransaction(work);
    }

    private static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value instanceof Boolean flag) {
                statement.setInt(i + 1, flag ? 1 : 0);
            } else if (value instanceof LocalDateTime moment) {
                statement.setString(i + 1, toText(moment));
            } else {
                statement.setObject(i + 1, value);
            }
        }
    }
}
